package com.eillance.appclone.ui

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import android.util.LruCache
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.eillance.appclone.BuildConfig
import com.eillance.appclone.R
import com.eillance.appclone.apk.Badge
import com.eillance.appclone.clone.BadgeColors
import com.eillance.appclone.clone.Clone
import com.eillance.appclone.clone.CloneException
import com.eillance.appclone.clone.CloneRepository
import com.eillance.appclone.icon.IconRenderer
import com.eillance.appclone.install.InstallHints
import com.eillance.appclone.launch.HomeShortcuts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Work that blocks the screen it belongs to. */
data class Work(val stage: CloneRepository.Stage, val progress: Float)

data class UiState(
    val screen: Screen = Screen.Home,
    /** Null until they are loaded. */
    val clones: List<Clone>? = null,
    val apps: List<InstalledApp>? = null,
    val work: Work? = null,
    /** The clone that was just made. */
    val ready: Clone? = null,
    val message: String? = null,
    /** What Android will ask, or has asked, before it installs a clone. */
    val guide: InstallGuide? = null,
)

class MainViewModel @JvmOverloads constructor(
    application: Application, private val hints: InstallHints = InstallHints(application),
) : AndroidViewModel(application) {
    private val repository = CloneRepository(application)
    private val shortcuts = HomeShortcuts(application)
    private val icons = IconRenderer(application.packageManager)
    private val iconCache = LruCache<Pair<String, Badge?>, Bitmap>(ICON_CACHE_SIZE)
    private val installed = InstalledApps(application.packageManager, application.packageName)

    private val mutableState = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = mutableState.asStateFlow()

    fun refresh() {
        viewModelScope.launch { mutableState.update { it.copy(clones = repository.all()) } }
    }

    suspend fun icon(packageName: String, badge: Badge?): Bitmap {
        val key = packageName to badge
        return iconCache[key] ?: withContext(Dispatchers.IO) { icons.render(packageName, badge) }.also { iconCache.put(key, it) }
    }

    fun back() = mutableState.update {
        when (it.screen) {
            is Screen.Create -> it.copy(screen = Screen.Picker)
            else -> it.copy(screen = Screen.Home)
        }
    }

    fun pick() {
        mutableState.update { it.copy(screen = Screen.Picker) }
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) {
                val clones = repository.all().filterIsInstance<Clone.Separate>().mapTo(HashSet()) { it.clone.packageName }
                installed.all(excluded = clones)
            }
            mutableState.update { it.copy(apps = apps) }
        }
    }

    fun choose(app: InstalledApp) {
        viewModelScope.launch {
            val number = repository.nextNumber(app.packageName)
            val obstacle = withContext(Dispatchers.IO) { repository.obstacle(app.packageName) }
            val mode = if (obstacle != null && BuildConfig.INSTALLS_APPS) Mode.SEPARATE else Mode.PROFILE
            val draft = Draft(Look("${app.label} $number", Badge("$number", BadgeColors.forNumber(number))), mode)
            mutableState.update { it.copy(screen = Screen.Create(app, draft)) }
        }
    }

    fun edit(draft: Draft) = mutableState.update { state ->
        val screen = state.screen
        if (screen is Screen.Create) state.copy(screen = screen.copy(draft = draft)) else state
    }

    fun create() {
        val screen = state.value.screen as? Screen.Create ?: return
        val draft = screen.draft
        val (name, badge) = draft.look.run { name to badge }
        when (draft.mode) {
            Mode.PROFILE -> work(name) {
                created(repository.createProfile(screen.app.packageName, name, badge, draft.hideGoogleServices))
            }
            Mode.SEPARATE -> install(name) {
                val (clone, unpatched) = repository.createSeparate(screen.app.packageName, name, badge, ::report)
                if (unpatched.isNotEmpty()) show(text(R.string.unpatched, unpatched.joinToString().isolated()))
                created(clone)
            }
        }
    }

    private fun created(clone: Clone) = mutableState.update { it.copy(screen = Screen.Home, ready = clone) }

    fun update(clone: Clone.Separate) = install(clone.name) { repository.update(clone.clone, ::report) }

    fun open(clone: Clone) = work(clone.name) { repository.open(clone) }

    fun stop(clone: Clone.InProfile) = work(clone.name) { repository.stop(clone.profile) }

    fun clearData(clone: Clone.InProfile) = work(clone.name) { repository.clearData(clone.profile) }

    fun changeLook(clone: Clone, look: Look): Unit = when (clone) {
        // Installs only if the profile has an app drawer entry, so there is nothing to explain in advance.
        is Clone.InProfile -> work(clone.name, onCancelled = { guide(wasStopped = true) { changeLook(clone, look) } }) {
            repository.changeLook(clone.profile, look.name, look.badge)
        }
        is Clone.Separate -> install(clone.name) { repository.changeLook(clone.clone, look.name, look.badge, ::report) }
    }

    fun addToHome(clone: Clone.InProfile) = work(clone.name) {
        if (!withContext(Dispatchers.IO) { shortcuts.pin(clone.profile) }) show(text(R.string.error_shortcut))
    }

    fun addToDrawer(clone: Clone.InProfile) = install(clone.name) { repository.addToDrawer(clone.profile) }

    fun delete(clone: Clone) = work(clone.name) {
        repository.delete(clone)
        if (clone is Clone.InProfile) shortcuts.disable(clone.profile)
    }

    /** Google Play requires a way to the policy inside the app. */
    fun openPrivacyPolicy() {
        val page = Intent(Intent.ACTION_VIEW, Uri.parse(text(R.string.privacy_policy_url))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            getApplication<Application>().startActivity(page)
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "privacy policy", e)
            show(text(R.string.error_browser))
        }
    }

    fun dismissReady() = mutableState.update { it.copy(ready = null) }

    /** Shows the guide without installing anything. */
    fun openGuide() = guide(wasStopped = false, onContinue = null)

    fun dismissGuide() = mutableState.update { it.copy(guide = null) }

    fun continueFromGuide() {
        val guide = state.value.guide ?: return
        hints.wereRead = true
        dismissGuide()
        guide.onContinue?.invoke()
    }

    private fun guide(wasStopped: Boolean, onContinue: (() -> Unit)?) =
        mutableState.update { it.copy(guide = InstallGuide(hints.needPermission(), wasStopped, onContinue)) }

    fun messageShown() = mutableState.update { it.copy(message = null) }

    private fun report(stage: CloneRepository.Stage, progress: Float) = mutableState.update { it.copy(work = Work(stage, progress)) }

    private fun show(message: String) = mutableState.update { it.copy(message = message) }

    private fun text(id: Int, vararg arguments: Any) = getApplication<Application>().getString(id, *arguments)

    /** Work that brings up Android's installer: explained before the first time, and again whenever it was stopped. */
    private fun install(name: String, block: suspend () -> Unit) {
        val start = { work(name, onCancelled = { guide(wasStopped = true) { install(name, block) } }, block) }
        if (hints.wereRead) start() else guide(wasStopped = false, start)
    }

    private fun work(name: String, onCancelled: (() -> Unit)? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CloneException) {
                Log.w(TAG, name, e)
                if (e is CloneException.Cancelled && onCancelled != null) onCancelled() else show(e.message(getApplication(), name))
            } finally {
                mutableState.update { it.copy(work = null) }
                refresh()
            }
        }
    }

    private companion object {
        const val TAG = "MainViewModel"
        const val ICON_CACHE_SIZE = 60
    }
}
