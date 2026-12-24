import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ReleaseKeystoreTest {
    @get:Rule
    val repository = TemporaryFolder()

    private lateinit var store: File

    @Before
    fun createStore() {
        store = repository.newFolder("keys").resolve("release.jks").apply { writeText("keystore") }
    }

    @Test
    fun aRelativeStoreFileIsLookedUpFromTheRepositoryRoot() {
        val keystore = parse("storeFile=keys/release.jks\nstorePassword=one\nkeyAlias=app\nkeyPassword=two\n")

        assertEquals(ReleaseKeystore(store, storePassword = "one", keyAlias = "app", keyPassword = "two"), keystore)
    }

    @Test
    fun anAbsoluteStoreFileIsTakenAsItIs() {
        val path = store.absolutePath.replace('\\', '/')

        assertEquals(store, parse("storeFile=$path\nstorePassword=one\nkeyAlias=app\nkeyPassword=two\n").storeFile)
    }

    @Test
    fun missingAndEmptyEntriesAreAnErrorThatNamesThem() {
        val error = assertThrows(KeystoreConfigException::class.java) {
            parse("storeFile=keys/release.jks\nstorePassword=one\nkeyPassword=\n")
        }

        assertTrue(error.message, "keyAlias" in error.message!! && "keyPassword" in error.message!!)
        assertFalse(error.message, "storePassword" in error.message!!)
    }

    @Test
    fun aStoreFileThatDoesNotExistIsAnErrorThatNamesIt() {
        val error = assertThrows(KeystoreConfigException::class.java) {
            parse("storeFile=keys/other.jks\nstorePassword=one\nkeyAlias=app\nkeyPassword=two\n")
        }

        assertTrue(error.message, "other.jks" in error.message!!)
    }

    @Test
    fun passwordsStayOutOfItsText() {
        val text = parse("storeFile=keys/release.jks\nstorePassword=one-1\nkeyAlias=app\nkeyPassword=two-2\n").toString()

        assertFalse(text, "one-1" in text || "two-2" in text)
    }

    private fun parse(config: String) = ReleaseKeystore.parse(config, repository.root)
}
