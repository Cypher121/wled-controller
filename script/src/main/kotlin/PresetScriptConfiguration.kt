package coffee.cypher.wledcontroller.script

import java.awt.Color
import kotlin.reflect.typeOf
import kotlin.script.experimental.annotations.KotlinScript
import kotlin.script.experimental.api.ScriptCompilationConfiguration
import kotlin.script.experimental.api.defaultImports
import kotlin.script.experimental.api.implicitReceivers
import kotlin.script.experimental.jvm.dependenciesFromCurrentContext
import kotlin.script.experimental.jvm.jvm

class PresetScriptConfiguration : ScriptCompilationConfiguration({
    defaultImports(
        "coffee.cypher.wledcontroller.script.*",
        "kotlin.time.DurationUnit.*",
        "kotlin.math.*",
    )

    defaultImports(Color::class)

    jvm {
        dependenciesFromCurrentContext(wholeClasspath = true)
    }

    implicitReceivers(typeOf<PresetScriptScope>())
})

@KotlinScript(
    fileExtension = "led.kts",
    compilationConfiguration = PresetScriptConfiguration::class,
)
abstract class PresetScript