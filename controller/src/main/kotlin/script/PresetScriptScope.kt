package coffee.cypher.wledcontroller.script

import coffee.cypher.wledcontroller.ddp.connection.send
import coffee.cypher.wledcontroller.ddp.device.DDPDevice
import java.awt.Color
import java.io.File
import java.net.InetSocketAddress
import kotlin.math.*
import kotlin.script.experimental.annotations.KotlinScript
import kotlin.script.experimental.api.implicitReceivers
import kotlin.script.experimental.api.valueOrThrow
import kotlin.script.experimental.host.toScriptSource
import kotlin.script.experimental.jvmhost.BasicJvmScriptingHost
import kotlin.time.DurationUnit
import kotlin.time.DurationUnit.*
import kotlin.time.TimeSource

@DslMarker
@Target(AnnotationTarget.CLASS, AnnotationTarget.TYPE)
annotation class PresetScope

@KotlinScript(
    fileExtension = "led.kts",
    compilationConfiguration = PresetScriptConfiguration::class,
)
abstract class PresetScript

@PresetScope
class PresetScriptScope {
    internal var title: String? = null
    internal val deviceParameters = mutableMapOf<String, LEDDeviceParameter>()
    internal val description = DescriptionScope()
    internal val timing = TimingScope()
    internal var segmentConfig: (SegmentConfigScope.() -> Unit)? = null
    internal var lightConfig: (LightConfigScope.() -> Unit)? = null
    internal var dynamicSegments = false

    @PresetScope
    inner class DescriptionScope {
        var title by this@PresetScriptScope::title

        fun device(name: String, config: DeviceScope.() -> Unit) {
            val scope = DeviceScope().apply(config)
            this@PresetScriptScope.deviceParameters[name] =
                LEDDeviceParameter(name, scope.minLength, scope.minHeight, scope.description)
        }

        fun timing(config: TimingScope.() -> Unit) = this@PresetScriptScope.timing.apply(config)

        fun dynamicSegments() {
            this@PresetScriptScope.dynamicSegments = true
        }
    }

    data class DeviceScope(var minLength: Int = 1, var minHeight: Int = 1, var description: String? = null)

    @PresetScope
    data class TimingScope(var updateRate: Int = 2, var timestampUnit: DurationUnit = MILLISECONDS)

    fun meta(config: DescriptionScope.() -> Unit) = description.apply(config)

    fun segments(config: SegmentConfigScope.() -> Unit) {
        segmentConfig = config
    }

    fun lights(config: LightConfigScope.() -> Unit) {
        lightConfig = config
    }
}

@PresetScope
class SegmentConfigScope(private val devices: Map<String, LEDDevice>) {
    internal val segmentAssignments = mutableMapOf<String, MutableMap<Pair<Int, Int>, Any>>()
    var time: Long = 0
        internal set

    fun device(name: String, config: LEDDevice.() -> Unit) =
        devices.getValue(name).apply(config)

    fun eachDevice(config: LEDDevice.() -> Unit) = devices.values.forEach(config)

    fun LEDDevice.groupBy(selector: LED.() -> Any?) {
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

@PresetScope
class LightConfigScope(internal var segments: Map<Any, Map<String, List<Pair<Int, Int>>>>) {
    internal val colorAssignments = mutableMapOf<String, MutableMap<Pair<Int, Int>, Color>>()
    var time: Long = 0
        internal set

    fun segment(segment: Any, config: SegmentedLED.() -> Color) {
        segments.getValue(segment).forEach { (device, leds) ->
            val firstLed = leds.minWith(compareBy({ it.second }, { it.first })).let { LED(it.first, it.second) }
            val lastLed = leds.maxWith(compareBy({ it.second }, { it.first })).let { LED(it.first, it.second) }

            leds.forEach { (ledX, ledY) ->
                colorAssignments.getOrPut(device, ::mutableMapOf)[ledX to ledY] =
                    config(SegmentedLED(segment, firstLed, lastLed, ledX, ledY))
            }
        }
    }

    fun eachSegment(config: SegmentedLED.() -> Color) = segments.keys.forEach { segment(it, config) }
}

open class LED(val x: Int, val y: Int)
class SegmentedLED(val segment: Any, val first: LED, val last: LED, x: Int, y: Int) : LED(x, y)

data class LEDDeviceParameter(val deviceName: String, val minLength: Int, val minHeight: Int, val description: String?)
data class LEDDevice(val deviceName: String, val length: Int, val height: Int)

fun main() {
    val preset = PresetScriptScope()

    BasicJvmScriptingHost().evalWithTemplate<PresetScript>(
        File("presets/bi2.led.kts").toScriptSource(),
        evaluation = {
            implicitReceivers(preset)
        }
    ).valueOrThrow()

    println("a")

    val boundDdpDevices = mapOf(
        preset.deviceParameters.keys.first() to DDPDevice.Strip(120, InetSocketAddress("wled-2.local", 4048))
    )

    val connections = boundDdpDevices.mapValues { it.value.connect() }

    val segmentScope = SegmentConfigScope(
        boundDdpDevices.mapValues { LEDDevice(it.key, it.value.length, 1) }
    ).apply(preset.segmentConfig!!)

    val segments = segmentScope.segmentAssignments.flatMap { (device, assignments) ->
        assignments.map { (coords, segment) ->
            segment to Triple(device, coords.first, coords.second)
        }
    }.groupBy { it.first }
        .mapValues { it.value.map(Pair<Any, Triple<String, Int, Int>>::second) }
        .mapValues { it.value.groupBy { it.first }.mapValues { it.value.map { it.second to it.third } } }

    val lightConfigScope = LightConfigScope(segments)

    val timeSource = TimeSource.Monotonic
    val presetStart = timeSource.markNow()

    while (true) {
        if (preset.dynamicSegments) {
            segmentScope.time = timeSource.markNow().minus(presetStart).toLong(preset.timing.timestampUnit)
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

        lightConfigScope.time = timeSource.markNow().minus(presetStart).toLong(preset.timing.timestampUnit)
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

        Thread.sleep((1000.0 / preset.timing.updateRate).toLong())
    }
}

/*
description {
            title = "flag"

            device("first") {
                minLength = 5
                description = "First device"
            }

            timing {
                updateRate = 60
                timestampUnit = MILLISECONDS
            }
        }

        segments {
            eachDevice {
                val segmentLength = ceil(length / 5.0).toInt()
                groupBy { x / segmentLength }
            }
        }

        lights {
            segment(0) {
                Color(91, 206, 250)
            }
            segment(1) {
                Color(245, 169, 184)
            }
            segment(2) {
                Color.WHITE
            }
            segment(3) {
                Color(245, 169, 184)
            }
            segment(4) {
                Color(91, 206, 250)
            }
        }
 */

/*
meta {
            title = "Christmas"

            device("first") {
                minLength = 8
                description = "First device"
            }

            timing {
                updateRate = 60
                timestampUnit = MILLISECONDS
            }
        }

        segments {
            device("first") {
                groupBy { x / 2 % 4 } // 4 groups of 2, repeating
            }
        }

        lights {
            val offset = (time / 500).toInt() % 4
            val colors = listOf(Color.RED, Color.GREEN, Color.YELLOW, Color.BLUE)

            for (s in 0..<4) {
                segment(s) {
                    colors[(s + offset) % 4]
                }
            }
        }



        meta {
            title = "Bi Lighting (Bad)"

            device("first") {
                minLength = 4
                description = "First device"
            }

            timing {
                updateRate = 60
                timestampUnit = MILLISECONDS
            }

            dynamicSegments()
        }

        segments {
            device("first") {
                val offset = length * time / 20_000
                val segmentLength = length / 8


                groupBy {
                    val offsetX = (x + offset) % length
                    val segmentX = offsetX % segmentLength
                    val part = segmentX * 2 / segmentLength

                    part.toInt() //TODO this is *not* good design. Restrict lambda return to int or string somehow?
                }
            }
        }

        val colorA = Color(0, 56, 168)
        val colorB = Color.MAGENTA

        lights {
            segment(0) {
                val segmentLength = last.x - first.x
                val currentOffset = x - first.x

                val blendSrc = currentOffset / segmentLength.toDouble()
                val blendDst = 1 - blendSrc

                val r = colorA.red * blendSrc + colorB.red * blendDst
                val g = colorA.green * blendSrc + colorB.green * blendDst
                val b = colorA.blue * blendSrc + colorB.blue * blendDst

                Color(r.toInt(), g.toInt(), b.toInt())
            }

            segment(1) {
                val segmentLength = last.x - first.x
                val currentOffset = x - first.x

                val blendDst = currentOffset / segmentLength.toDouble()
                val blendSrc = 1 - blendDst

                val r = colorA.red * blendSrc + colorB.red * blendDst
                val g = colorA.green * blendSrc + colorB.green * blendDst
                val b = colorA.blue * blendSrc + colorB.blue * blendDst

                Color(r.toInt(), g.toInt(), b.toInt())
            }
        }
 */