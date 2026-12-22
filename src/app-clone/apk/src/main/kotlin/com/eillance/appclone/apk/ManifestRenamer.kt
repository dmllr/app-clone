package com.eillance.appclone.apk

/** Rewrites a manifest so that the app installs beside its original. Class names keep pointing at the original code. */
class ManifestRenamer(
    private val identity: CloneIdentity,
    private val names: OwnedNames,
    private val label: String,
    private val string: (Int) -> String?,
) {
    fun rename(manifest: XmlElement) {
        manifest.setPlain("package", ResValue.string(identity.target))
        for (attr in SHARED_USER) manifest.remove(attr)
        manifest.children.removeAll { it.name == "original-package" }
        duplicatePermissions(manifest)
        manifest.descendants().forEach(::renameElement)
        manifest.children("application").forEach(::relabel)
    }

    private fun duplicatePermissions(manifest: XmlElement) {
        val originals = manifest.children.toList()
        for (element in originals) {
            val name = element[AndroidAttr.NAME]?.resolve(string) ?: continue
            if (name !in names.permissions || element.name !in PERMISSION_ELEMENTS) continue
            element[AndroidAttr.NAME] = ResValue.string(identity.derived(name))
            if (identity.derived(name) == identity.constant(name)) continue
            val constant = XmlElement(element.name, element.namespace, element.attributes.toMutableList(), element.children, element.line)
            constant[AndroidAttr.NAME] = ResValue.string(identity.constant(name))
            manifest.children += constant
        }
    }

    private fun renameElement(element: XmlElement) {
        if (element.name in COMPONENTS) CLASS_ATTRS.forEach { attr -> element.rewrite(attr, ::qualify) }
        for (attr in PERMISSION_ATTRS) element.rewrite(attr) { if (it in names.permissions) identity.derived(it) else it }
        element.rewrite(AndroidAttr.PROCESS, identity::renameOwned)
        element.rewrite(AndroidAttr.TASK_AFFINITY, identity::renameOwned)
        element.rewrite(AndroidAttr.SCHEME) { if (it == identity.source) identity.target else it }
        element.rewrite(AndroidAttr.TARGET_PACKAGE) { if (it == identity.source) identity.target else it }
        element.rewrite(AndroidAttr.AUTHORITIES) { authorities ->
            authorities.split(';').filter(String::isNotEmpty)
                .flatMap { listOf(identity.derived(it), identity.constant(it)) }
                .distinct().joinToString(";")
        }
        element.remove(AndroidAttr.TEST_ONLY)
    }

    private fun relabel(application: XmlElement) {
        application[AndroidAttr.LABEL] = ResValue.string(label)
        for (activity in application.children) {
            if (activity.isLauncherEntry() && activity[AndroidAttr.LABEL] != null) activity[AndroidAttr.LABEL] = ResValue.string(label)
        }
    }

    private fun qualify(name: String): String = when {
        name.startsWith(".") -> identity.source + name
        '.' !in name -> "${identity.source}.$name"
        else -> name
    }

    private fun XmlElement.rewrite(attr: AndroidAttr, transform: (String) -> String) {
        val old = get(attr)?.resolve(string) ?: return
        val new = transform(old)
        if (new != old) set(attr, ResValue.string(new))
    }

    companion object {
        private val SHARED_USER =
            listOf(AndroidAttr.SHARED_USER_ID, AndroidAttr.SHARED_USER_LABEL, AndroidAttr.SHARED_USER_MAX_SDK_VERSION)
        private val COMPONENTS =
            setOf("application", "activity", "activity-alias", "service", "receiver", "provider", "instrumentation")
        private val CLASS_ATTRS = listOf(
            AndroidAttr.NAME, AndroidAttr.TARGET_ACTIVITY, AndroidAttr.BACKUP_AGENT, AndroidAttr.APP_COMPONENT_FACTORY,
            AndroidAttr.MANAGE_SPACE_ACTIVITY, AndroidAttr.PARENT_ACTIVITY_NAME, AndroidAttr.ZYGOTE_PRELOAD_NAME,
        )
        private val PERMISSION_ATTRS =
            listOf(AndroidAttr.PERMISSION, AndroidAttr.READ_PERMISSION, AndroidAttr.WRITE_PERMISSION)
        private val PERMISSION_ELEMENTS =
            setOf("permission", "permission-tree", "permission-group", "uses-permission", "uses-permission-sdk-23")
    }
}

internal fun XmlElement.isLauncherEntry(): Boolean =
    (name == "activity" || name == "activity-alias") && children("intent-filter").any { filter ->
        filter.children("category").any { it.string(AndroidAttr.NAME) == "android.intent.category.LAUNCHER" }
    }
