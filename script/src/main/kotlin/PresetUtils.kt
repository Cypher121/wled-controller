package coffee.cypher.wledcontroller.script

import java.awt.Color
import java.awt.color.ColorSpace
import kotlin.math.cbrt

fun blend(
    src: Color,
    dst: Color,
    t: Number,
    colorSpace: ColorSpace = OklabColorSpace
): Color {
    val tFloat = t.toFloat()

    val srcComponents = src.getColorComponents(colorSpace, null)
    val dstComponents = dst.getColorComponents(colorSpace, null)

    val resultComponents = srcComponents
        .zip(dstComponents)
        .map { it.first * (1 - tFloat) + it.second * tFloat }
        .toFloatArray()

    //Color(colorSpace, resultComponents, 1f) checks components are in 0..1 range
    //even though components outside that range are valid for spaces like Oklab. Convert first, then construct.
    return Color(ColorSpace.getInstance(ColorSpace.CS_sRGB), colorSpace.toRGB(resultComponents), 1f)
}

object OklabColorSpace : ColorSpace(TYPE_Lab, 3) {
    private fun readResolve(): Any = OklabColorSpace

    override fun toRGB(colorvalue: FloatArray): FloatArray =
        getInstance(CS_LINEAR_RGB).toRGB(toLRGB(colorvalue)).map { it.coerceIn(0f..1f) }.toFloatArray()

    override fun fromRGB(rgbvalue: FloatArray): FloatArray =
        getInstance(CS_LINEAR_RGB).fromRGB(rgbvalue).let(this::fromLRGB)

    override fun toCIEXYZ(colorvalue: FloatArray): FloatArray =
        getInstance(CS_LINEAR_RGB).toCIEXYZ(toLRGB(colorvalue))

    override fun fromCIEXYZ(colorvalue: FloatArray): FloatArray =
        getInstance(CS_LINEAR_RGB).fromCIEXYZ(colorvalue).let(this::fromLRGB)

    fun fromLRGB(lrgbvalue: FloatArray): FloatArray {
        val (r, g, b) = lrgbvalue

        val l = 0.41222146 * r + 0.5363325363 * g + 0.0514459929 * b
        val m = 0.2119035 * r + 0.6806995451 * g + 0.1073969566 * b
        val s = 0.08830246 * r + 0.2817188376 * g + 0.6299787005 * b

        val ll = cbrt(l)
        val mm = cbrt(m)
        val ss = cbrt(s)

        return floatArrayOf(
            (0.2104542553 * ll + 0.7936177850 * mm - 0.0040720468 * ss).toFloat(),
            (1.9779984951 * ll - 2.4285922050 * mm + 0.4505937099 * ss).toFloat(),
            (0.0259040371 * ll + 0.7827717662 * mm - 0.8086757660 * ss).toFloat(),
        )
    }

    private fun toLRGB(colorvalue: FloatArray): FloatArray {
        val (lp, a, b) = colorvalue

        val ll = lp + 0.3963377774 * a + 0.2158037573 * b
        val mm = lp - 0.1055613458 * a - 0.0638541728 * b
        val ss = lp - 0.0894841775 * a - 1.2914855480 * b

        val l = ll * ll * ll
        val m = mm * mm * mm
        val s = ss * ss * ss

        return floatArrayOf(
            (+4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s).toFloat(),
            (-1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s).toFloat(),
            (-0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s).toFloat(),
        )
    }
}

fun PresetScriptScope.MetaScope.mainDevice(config: PresetScriptScope.DeviceScope.() -> Unit = {}) =
    device("Main", config)
