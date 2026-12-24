import java.io.File
import java.io.StringReader
import java.util.Properties
import org.gradle.api.file.RegularFile
import org.gradle.api.provider.ProviderFactory

private const val KEYSTORE = "CATHODE_KEYSTORE"
private const val STORE_PASSWORD = "CATHODE_STORE_PASSWORD"

/** Android takes no version code above 2,100,000,000. */
private const val MAJORS = 200_000

/**
 * The version code of a release version `X.Y.Z`: `X*10000 + Y*100 + Z`, Y and Z below 100. The updater compares
 * releases with the same formula (`core:update`'s `Version.code`), so a newer tag is always a higher code.
 */
fun versionCodeOf(name: String): Int {
    val numbers = Regex("""(\d+)\.(\d+)\.(\d+)""").matchEntire(name)?.groupValues?.drop(1)?.map(String::toIntOrNull)
    val (major, minor, patch) = requireNotNull(numbers) {
        "cathode.version must be X.Y.Z (a release tag without its v), not '$name'"
    }
    require(major != null && major < MAJORS && minor != null && minor < 100 && patch != null && patch < 100) {
        "cathode.version '$name': minor and patch must stay below 100, major below $MAJORS"
    }
    return major * 10_000 + minor * 100 + patch
}

/** The release key: a PKCS12 store whose key, alias `cathode`, shares the store's password. */
class ReleaseKey(val store: File, val password: String) {
    val alias = "cathode"
}

/**
 * The release key from `CATHODE_KEYSTORE` and `CATHODE_STORE_PASSWORD` in the environment (GitHub Actions), else from
 * the same two names in [properties] (the git-ignored `signing.properties`); null when neither has both.
 */
fun releaseKey(providers: ProviderFactory, properties: RegularFile): ReleaseKey? =
    releaseKeyOf({ providers.environmentVariable(it).orNull }, providers.fileContents(properties).asText.orNull)

internal fun releaseKeyOf(environment: (String) -> String?, properties: String?): ReleaseKey? {
    fun key(of: (String) -> String?): ReleaseKey? {
        val store = of(KEYSTORE)?.takeIf(String::isNotBlank) ?: return null
        val password = of(STORE_PASSWORD)?.takeIf(String::isNotBlank) ?: return null
        return ReleaseKey(File(store), password)
    }
    return key(environment) ?: properties?.let { text ->
        val values = Properties().apply { load(StringReader(text)) }
        key(values::getProperty)
    }
}
