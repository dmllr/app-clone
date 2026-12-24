import org.gradle.api.GradleException
import java.io.File
import java.io.StringReader
import java.util.Properties

class KeystoreConfigException(message: String) : GradleException(message)

/** The key that signs releases, described by `<repo>/keystore.config`, which git ignores. */
data class ReleaseKeystore(
    val storeFile: File,
    val storePassword: String,
    val keyAlias: String,
    val keyPassword: String,
) {
    /** Leaves the passwords out, so that they cannot reach a log. */
    override fun toString(): String = "ReleaseKeystore(storeFile=$storeFile, keyAlias=$keyAlias)"

    companion object {
        const val CONFIG = "keystore.config"
        private const val STORE_FILE = "storeFile"
        private const val STORE_PASSWORD = "storePassword"
        private const val KEY_ALIAS = "keyAlias"
        private const val KEY_PASSWORD = "keyPassword"
        private val KEYS = listOf(STORE_FILE, STORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD)

        /** Reads the text of the config; a relative store file counts from [root]. */
        fun parse(config: String, root: File): ReleaseKeystore {
            val properties = Properties().apply { load(StringReader(config)) }
            val missing = KEYS.filter { properties.getProperty(it).isNullOrBlank() }
            if (missing.isNotEmpty()) throw KeystoreConfigException("$CONFIG lacks $missing")
            val store = root.resolve(properties.getProperty(STORE_FILE))
            if (!store.isFile) {
                throw KeystoreConfigException("$CONFIG: no keystore at $store; write its path with forward slashes")
            }
            return ReleaseKeystore(
                storeFile = store,
                storePassword = properties.getProperty(STORE_PASSWORD),
                keyAlias = properties.getProperty(KEY_ALIAS),
                keyPassword = properties.getProperty(KEY_PASSWORD),
            )
        }
    }
}
