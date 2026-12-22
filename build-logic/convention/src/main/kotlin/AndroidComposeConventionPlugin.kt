import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType

/**
 * Compose sur foundation, sans Material : l'interface de Popote est un système maison
 * (leçon de Topo, atelier/DESIGN.md §3). Le BOM pilote toutes les versions Compose.
 */
class AndroidComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
            extensions.getByType<CommonExtension>().buildFeatures.compose = true

            val bom = libs.findLibrary("androidx-compose-bom").get()
            dependencies {
                add("implementation", platform(bom))
                add("implementation", libs.findLibrary("androidx-compose-foundation").get())
                add("implementation", libs.findLibrary("androidx-compose-ui").get())
                add("implementation", libs.findLibrary("androidx-compose-ui-tooling-preview").get())
                add("debugImplementation", libs.findLibrary("androidx-compose-ui-tooling").get())
            }

            // Les textes visibles vivent dans strings.xml ; rattachée à `check`.
            val checkTask = tasks.register("checkHardcodedUiText", HardcodedUiTextCheck::class.java) {
                sources.from(fileTree("src/main/java") { include("**/*.kt") })
                report.set(layout.buildDirectory.file("reports/hardcoded-ui-text.txt"))
            }
            tasks.matching { it.name == "check" }.configureEach { dependsOn(checkTask) }
        }
    }
}
