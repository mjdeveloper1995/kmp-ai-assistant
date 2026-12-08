import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

const val COMPILE_SDK = 37
const val MIN_SDK = 26

/**
 * One place for the targets every shared module builds for:
 * Android, Desktop (JVM) and iOS (device + Apple silicon simulator).
 * Namespace comes from the module path, e.g. :core:ai -> dev.mayurjain.saathi.core.ai
 */
class KmpLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        pluginManager.apply("com.android.kotlin.multiplatform.library")

        val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
        fun lib(alias: String) = libs.findLibrary(alias).get()

        extensions.configure<KotlinMultiplatformExtension> {

            extensions.configure<KotlinMultiplatformAndroidLibraryTarget>("android") {
                namespace = "dev.mayurjain.saathi" + path.replace(':', '.').replace('-', '_')
                compileSdk { version = release(COMPILE_SDK) { minorApiLevel = 1 } }
                minSdk = MIN_SDK
                compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
                withHostTest { }
            }

            jvm("desktop") {
                compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
            }
            iosArm64()
            iosSimulatorArm64()

            applyDefaultHierarchyTemplate()

            sourceSets.getByName("commonMain").dependencies {
                implementation(lib("kotlinx-coroutines-core"))
            }
            sourceSets.getByName("commonTest").dependencies {
                implementation(kotlin("test"))
                implementation(lib("kotlinx-coroutines-test"))
                implementation(lib("turbine"))
            }
            compilerOptions {
                freeCompilerArgs.add("-Xexpect-actual-classes")
            }
        }
    }
}
