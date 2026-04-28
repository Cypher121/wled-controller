package coffee.cypher.wledcontroller.script

import java.awt.Color
import kotlin.time.DurationUnit

@DslMarker
@Target(AnnotationTarget.CLASS, AnnotationTarget.TYPE)
annotation class PresetScope

@PresetScope
interface PresetScriptScope {
    fun meta(config: MetaScope.() -> Unit)
    fun segments(config: SegmentConfigScope.() -> Unit)
    fun lights(config: LightConfigScope.() -> Unit)

    @PresetScope
    interface MetaScope {
        var title: String?

        fun device(name: String, config: DeviceScope.() -> Unit)
        fun timing(config: TimingScope.() -> Unit)
        fun dynamicSegments()

    }

    @PresetScope
    interface TimingScope {
        var refreshRate: Int
        var timestampUnit: DurationUnit

    }

    @PresetScope
    interface DeviceScope {
        var minLength: Int
        var minHeight: Int
        var description: String?
    }
}

@PresetScope
interface SegmentConfigScope {
    val time: Long

    fun device(name: String, config: LEDDevice.() -> Unit): LEDDevice
    fun eachDevice(config: LEDDevice.() -> Unit)

    fun LEDDevice.groupBy(selector: LED.() -> Any?)
}

@PresetScope
interface LightConfigScope {
    val time: Long

    fun segment(segment: Any, config: SegmentedLED.() -> Color)
    fun eachSegment(config: SegmentedLED.() -> Color)
}