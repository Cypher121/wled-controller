package coffee.cypher.wledcontroller.script

import coffee.cypher.wledcontroller.ddp.connection.send
import coffee.cypher.wledcontroller.ddp.device.DDPDevice
import java.awt.Color
import java.io.File
import java.net.InetSocketAddress
import java.security.MessageDigest
import kotlin.math.*
import kotlin.script.experimental.api.*
import kotlin.script.experimental.host.ScriptingHostConfiguration
import kotlin.script.experimental.host.toScriptSource
import kotlin.script.experimental.jvm.compilationCache
import kotlin.script.experimental.jvm.jvm
import kotlin.script.experimental.jvmhost.BasicJvmScriptingHost
import kotlin.script.experimental.jvmhost.CompiledScriptJarsCache
import kotlin.time.DurationUnit
import kotlin.time.DurationUnit.*
import kotlin.time.TimeSource

const val PRESET = "purple"

class PresetScriptScopeImpl : PresetScriptScope {
    internal val meta = MetaScopeImpl()
    internal var segmentConfig: (SegmentConfigScope.() -> Unit)? = null
    internal var lightConfig: (LightConfigScope.() -> Unit)? = null

    class MetaScopeImpl : PresetScriptScope.MetaScope {
        override var title: String? = null
        internal var dynamicSegments = false
        internal val timing = TimingScopeImpl()
        internal val deviceParameters = mutableMapOf<String, LEDDeviceParameter>()

        override fun device(name: String, config: PresetScriptScope.DeviceScope.() -> Unit) {
            val scope = DeviceScopeImpl().apply(config)
            deviceParameters[name] =
                LEDDeviceParameter(name, scope.minLength, scope.minHeight, scope.description)
        }

        override fun timing(config: PresetScriptScope.TimingScope.() -> Unit) {
            timing.apply(config)
        }

        override fun dynamicSegments() {
            dynamicSegments = true
        }
    }

    data class DeviceScopeImpl(
        override var minLength: Int = 1,
        override var minHeight: Int = 1,
        override var description: String? = null,
    ) : PresetScriptScope.DeviceScope

    data class TimingScopeImpl(
        override var refreshRate: Int = 2,
        override var timestampUnit: DurationUnit = MILLISECONDS,
    ) : PresetScriptScope.TimingScope

    override fun meta(config: PresetScriptScope.MetaScope.() -> Unit) {
        meta.apply(config)
    }

    override fun segments(config: SegmentConfigScope.() -> Unit) {
        segmentConfig = config
    }

    override fun lights(config: LightConfigScope.() -> Unit) {
        lightConfig = config
    }
}

class SegmentConfigScopeImpl(private val devices: Map<String, LEDDevice>) : SegmentConfigScope {
    internal val segmentAssignments = mutableMapOf<String, MutableMap<Pair<Int, Int>, Any>>()
    override var time: Long = 0

    override fun device(name: String, config: LEDDevice.() -> Unit) =
        devices.getValue(name).apply(config)

    override fun eachDevice(config: LEDDevice.() -> Unit) = devices.values.forEach(config)

    override fun LEDDevice.groupBy(selector: LED.() -> Any?) {
        (0..<length).forEach { x ->
            (0..<height).forEach { y ->
                val key = selector(LED(x, y))

                if (key != null) {
                    if ((x to y) in segmentAssignments.getOrPut(deviceName, ::mutableMapOf)) {
                        throw IllegalArgumentException(
                            "Multiple segments assigned to ${
                                LED(
                                    x,
                                    y
                                )
                            } on device $deviceName"
                        )
                    }

                    segmentAssignments.getValue(deviceName)[x to y] = key
                }
            }
        }
    }
}

class LightConfigScopeImpl(internal var segments: Map<Any, Map<String, List<Pair<Int, Int>>>>) : LightConfigScope {
    internal val colorAssignments = mutableMapOf<String, MutableMap<Pair<Int, Int>, Color>>()
    override var time: Long = 0

    override fun segment(segment: Any, config: SegmentedLED.() -> Color) {
        segments.getValue(segment).forEach { (device, leds) ->
            val firstLed = leds.minWith(compareBy({ it.second }, { it.first })).let { LED(it.first, it.second) }
            val lastLed = leds.maxWith(compareBy({ it.second }, { it.first })).let { LED(it.first, it.second) }

            leds.forEach { (ledX, ledY) ->
                colorAssignments.getOrPut(device, ::mutableMapOf)[ledX to ledY] =
                    config(SegmentedLED(segment, firstLed, lastLed, ledX, ledY))
            }
        }
    }

    override fun eachSegment(config: SegmentedLED.() -> Color) = segments.keys.forEach { segment(it, config) }
}


fun main() {
    val preset = PresetScriptScopeImpl()

    BasicJvmScriptingHost(ScriptingHostConfiguration {
        jvm {
            compilationCache(CompiledScriptJarsCache { script, _ ->
                val digest = MessageDigest.getInstance("SHA-1")
                digest.reset()
                digest.update(script.text.toByteArray())

                val sha1 = digest.digest().joinToString(separator = "") { it.toUByte().toString(16) }

                File("cache/${sha1.take(32)}.jar")
            })
        }
    }).evalWithTemplate<PresetScript>(
        File("presets/$PRESET.led.kts").toScriptSource(),
        evaluation = {
            implicitReceivers(preset)
        }
    ).valueOrThrow()

    val boundDdpDevices = mapOf(
        preset.meta.deviceParameters.keys.first() to DDPDevice.Strip(120, InetSocketAddress("wled-2.local", 4048))
    )

    val connections = boundDdpDevices.mapValues { it.value.connect() }

    val segmentScope = SegmentConfigScopeImpl(
        boundDdpDevices.mapValues { LEDDevice(it.key, it.value.length, 1) }
    ).apply(preset.segmentConfig!!)

    val segments = segmentScope.segmentAssignments.flatMap { (device, assignments) ->
        assignments.map { (coords, segment) ->
            segment to Triple(device, coords.first, coords.second)
        }
    }.groupBy { it.first }
        .mapValues { it.value.map(Pair<Any, Triple<String, Int, Int>>::second) }
        .mapValues { it.value.groupBy { it.first }.mapValues { it.value.map { it.second to it.third } } }

    val lightConfigScope = LightConfigScopeImpl(segments)

    val timeSource = TimeSource.Monotonic
    val presetStart = timeSource.markNow()

    while (true) {
        if (preset.meta.dynamicSegments) {
            segmentScope.time = timeSource.markNow().minus(presetStart).toLong(preset.meta.timing.timestampUnit)
            segmentScope.segmentAssignments.clear()
            segmentScope.apply(preset.segmentConfig!!)

            lightConfigScope.segments = segmentScope.segmentAssignments.flatMap { (device, assignments) ->
                assignments.map { (coords, segment) ->
                    segment to Triple(device, coords.first, coords.second)
                }
            }.groupBy { it.first }
                .mapValues { it.value.map(Pair<Any, Triple<String, Int, Int>>::second) }
                .mapValues { it.value.groupBy { it.first }.mapValues { it.value.map { it.second to it.third } } }
        }

        lightConfigScope.time = timeSource.markNow().minus(presetStart).toLong(preset.meta.timing.timestampUnit)
        lightConfigScope.colorAssignments.clear()

        lightConfigScope.apply(preset.lightConfig!!)

        lightConfigScope.colorAssignments.forEach { (device, assignments) ->
            val ddpDevice = boundDdpDevices.getValue(device)
            val colors = MutableList(ddpDevice.length) { Color.BLACK }

            assignments.forEach { (coords, color) ->
                colors[coords.second * ddpDevice.length + coords.first] = color
            }

            connections.getValue(device).send(colors)
        }

        Thread.sleep((1000.0 / preset.meta.timing.refreshRate).toLong())
    }
}
