package coffee.cypher.wledcontroller.script

open class LED(val x: Int, val y: Int)
class SegmentedLED(val segment: Any, val first: LED, val last: LED, x: Int, y: Int) : LED(x, y)

data class LEDDeviceParameter(val deviceName: String, val minLength: Int, val minHeight: Int, val description: String?)
data class LEDDevice(val deviceName: String, val length: Int, val height: Int)