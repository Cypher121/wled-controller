# WLED controller

A Kotlin/JVM project to control WLED light strips in real time over DDP. Patterns are defined using a custom Kotlin DSL.

The Compose UI is not currently implemented. To use, create a script in `presets/`, then change the preset name and InetSocketAddress of the device in `controller/src/main/kotlin/script/PresetScriptScope.kt`, then run the controller subproject with PresetScriptScopeKt as main class.