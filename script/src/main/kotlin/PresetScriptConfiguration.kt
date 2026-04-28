import kotlin.reflect.typeOf
import kotlin.script.experimental.api.ScriptCompilationConfiguration
import kotlin.script.experimental.api.defaultImports
import kotlin.script.experimental.api.implicitReceivers
import kotlin.script.experimental.jvm.jvm

class PresetScriptConfiguration : ScriptCompilationConfiguration({
    defaultImports("coffee.cypher.wledcontroller.util.*", "coffee.cypher.wledcontroller.script.*")

    jvm {
    }

    implicitReceivers(typeOf<PresetScriptScope>())
})