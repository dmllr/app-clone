package com.eillance.appclone.clone

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import com.eillance.appclone.BuildConfig
import com.eillance.appclone.apk.ApkFormatException
import com.eillance.appclone.apk.Badge
import com.eillance.appclone.apk.CloneSpec
import com.eillance.appclone.apk.PackageNaming
import com.eillance.appclone.engine.Profile
import com.eillance.appclone.engine.ProfileStore
import com.eillance.appclone.engine.host.ProfileLauncher
import com.eillance.appclone.install.InstallResult
import com.eillance.appclone.install.PackageInstalls
import com.eillance.appclone.launch.DrawerApps
import com.eillance.appclone.launch.HomeShortcuts
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Makes, lists, opens and removes clones of both kinds. */
class CloneRepository(private val context: Context) {
    private val packages = context.packageManager
    private val profiles = ProfileStore(context)
    private val launcher = ProfileLauncher(context)
    private val separate = SeparateCloneStore(context)
    private val lost = LostClones(context)
    private val installs = PackageInstalls(context)
    private val factory = ApkFactory(context)
    /** Null in a build that cannot install apps, which must leave the entries of a build beside it alone. */
    private val drawerApps = if (BuildConfig.INSTALLS_APPS) DrawerApps(context, factory, installs) else null
    private val shortcuts = HomeShortcuts(context)

    enum class Stage { PATCHING, INSTALLING }

    suspend fun all(): List<Clone> = withContext(Dispatchers.IO) {
        val running = launcher.running()
        val inProfiles = profiles.all().map { Clone.InProfile(it, it.id in running) }
        val installed = separateClones().map { (clone, version) ->
            Clone.Separate(clone, version(clone.sourcePackage)?.takeIf { it.first > version.first }?.second)
        }
        (inProfiles + installed).sortedBy { it.createdAt }
    }

    /** Proposes a badge. Numbers count from 2, because the original is the first copy, and repeat when all that fit are taken. */
    suspend fun nextNumber(packageName: String): Int = withContext(Dispatchers.IO) {
        val used = profiles.all().filter { it.packageName == packageName }.map { it.badgeText } +
            separateClones().filter { (clone, _) -> clone.sourcePackage == packageName }.map { (clone, _) -> clone.badgeText }
        BADGE_NUMBERS.firstOrNull { it.toString() !in used } ?: BADGE_NUMBERS.first
    }

    /** Clones may share a badge, so their package names count on their own. */
    private fun freePackageNumber(packageName: String): Int {
        val taken = (packages.getInstalledPackages(0).map { it.packageName } + separate.all().map { it.packageName })
            .mapNotNull(PackageNaming::parse).filter { (source, _) -> source == packageName }.mapTo(HashSet()) { (_, number) -> number }
        return generateSequence(BADGE_NUMBERS.first) { it + 1 }.first { it !in taken }
    }

    fun obstacle(packageName: String): ProfileLauncher.Obstacle? = launcher.obstacle(packageName)

    @Throws(CloneException::class)
    suspend fun createProfile(packageName: String, name: String, badge: Badge, hideGoogleServices: Boolean): Clone = translating {
        launcher.obstacle(packageName)?.let { throw CloneException.Blocked(it) }
        val profile = Profile(
            id = profiles.nextId(), packageName = packageName, name = name, badgeText = badge.text, badgeColor = badge.color,
            hideGoogleServices = hideGoogleServices, token = UUID.randomUUID().toString(), createdAt = System.currentTimeMillis(),
        )
        profiles.save(profile)
        Clone.InProfile(profile, isRunning = false)
    }

    /** The second value lists names of the original that remain in the clone's code. */
    @Throws(CloneException::class)
    suspend fun createSeparate(
        packageName: String, name: String, badge: Badge, onProgress: (Stage, Float) -> Unit,
    ): Pair<Clone, Set<String>> = translating {
        val apks = factory.installedApks(packageName)
        val target = PackageNaming.choose(apks, packageName, freePackageNumber(packageName))
        val clone = SeparateClone(target, packageName, name, badge.text, badge.color, System.currentTimeMillis())
        val unpatched = install(clone, onProgress)
        Clone.Separate(clone, newVersion = null) to unpatched
    }

    /** Rebuilds [clone] from the original's current version, keeping its data. */
    @Throws(CloneException::class)
    suspend fun update(clone: SeparateClone, onProgress: (Stage, Float) -> Unit) {
        translating { install(clone, onProgress) }
    }

    private suspend fun install(clone: SeparateClone, onProgress: (Stage, Float) -> Unit): Set<String> {
        val (_, number) = checkNotNull(PackageNaming.parse(clone.packageName)) { "${clone.packageName} is not the name of a clone" }
        val spec = CloneSpec(clone.sourcePackage, clone.packageName, "$number", clone.name, Badge(clone.badgeText, clone.badgeColor))
        onProgress(Stage.PATCHING, 0f)
        return factory.make(factory.installedApks(clone.sourcePackage), spec, { onProgress(Stage.PATCHING, it) }) { result ->
            onProgress(Stage.INSTALLING, 1f)
            // Recorded first: this process may die behind the installer's dialog.
            separate.save(clone)
            val outcome = installs.install(clone.packageName, result.apks)
            // A failed update leaves the clone as it was.
            if (outcome != InstallResult.Success && version(clone.packageName) == null) separate.remove(clone.packageName)
            outcome.orThrow()
            result.unpatchedNames
        }
    }

    @Throws(CloneException::class)
    suspend fun open(clone: Clone) = translating {
        when (clone) {
            is Clone.InProfile -> launcher.launch(clone.profile)?.let { throw CloneException.Blocked(it) }
            is Clone.Separate -> {
                val intent = packages.getLaunchIntentForPackage(clone.clone.packageName)
                    ?: throw CloneException.Blocked(ProfileLauncher.Obstacle.NO_LAUNCHER_ACTIVITY)
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    suspend fun stop(profile: Profile) = withContext(Dispatchers.IO) { launcher.stop(profile.id) }

    suspend fun clearData(profile: Profile) = withContext(Dispatchers.IO) {
        launcher.stop(profile.id)
        profiles.clearData(profile.id)
    }

    @Throws(CloneException::class)
    suspend fun changeLook(profile: Profile, name: String, badge: Badge) = translating {
        val changed = profile.copy(name = name, badgeText = badge.text, badgeColor = badge.color)
        profiles.save(changed)
        shortcuts.update(changed)
        // Last, because the user can stop this installation.
        if (drawerApps?.isInstalled(changed) == true) drawerApps.install(changed).orThrow()
    }

    /** Rebuilds [clone], whose APK contains its name and badge, from the original's current version, keeping its data. */
    @Throws(CloneException::class)
    suspend fun changeLook(clone: SeparateClone, name: String, badge: Badge, onProgress: (Stage, Float) -> Unit) =
        update(clone.copy(name = name, badgeText = badge.text, badgeColor = badge.color), onProgress)

    @Throws(CloneException::class)
    suspend fun addToDrawer(profile: Profile) = translating {
        checkNotNull(drawerApps) { "This build cannot install apps" }.install(profile).orThrow()
    }

    @Throws(CloneException::class)
    suspend fun delete(clone: Clone) = translating {
        when (clone) {
            is Clone.InProfile -> {
                if (drawerApps?.isInstalled(clone.profile) == true) drawerApps.uninstall(clone.profile).orThrow()
                launcher.delete(clone.profile.id)
            }
            is Clone.Separate -> {
                installs.uninstall(clone.clone.packageName).orThrow()
                separate.remove(clone.clone.packageName)
            }
        }
    }

    /**
     * Separate clones that are installed, with their versions. A record without an app stays: the app may be on its way
     * through the installer at this moment. The name and badge come from the app: the record is ahead of it while a change
     * waits for the installer, and stays so if the user stops it.
     */
    private fun separateClones(): List<Pair<SeparateClone, Pair<Long, String>>> {
        val recorded = separate.all()
        val found = lost.find(known = recorded.mapTo(HashSet()) { it.packageName }).onEach(separate::save)
        return (recorded + found).mapNotNull { clone ->
            val info = packageInfo(clone.packageName) ?: return@mapNotNull null
            val app = info.applicationInfo ?: return@mapNotNull null
            clone.asInstalled(app, packages) to info.version
        }
    }

    private fun InstallResult.orThrow() = when (this) {
        InstallResult.Success -> Unit
        InstallResult.Cancelled -> throw CloneException.Cancelled()
        is InstallResult.Failure -> throw CloneException.Refused(reason)
    }

    private suspend fun <T> translating(block: suspend () -> T): T = withContext(Dispatchers.IO) {
        try {
            block()
        } catch (e: ApkFormatException) {
            throw CloneException.Unsupported(e.message.orEmpty(), e)
        } catch (e: IOException) {
            throw CloneException.Storage(e.message.orEmpty(), e)
        } catch (_: PackageManager.NameNotFoundException) {
            throw CloneException.Blocked(ProfileLauncher.Obstacle.NOT_INSTALLED)
        }
    }

    private fun version(packageName: String): Pair<Long, String>? = packageInfo(packageName)?.version

    private val PackageInfo.version: Pair<Long, String> get() = longVersionCode to versionName.orEmpty()

    private fun packageInfo(packageName: String): PackageInfo? = try {
        packages.getPackageInfo(packageName, PackageManager.GET_META_DATA)
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    private companion object {
        val BADGE_NUMBERS = 2..99
    }
}
