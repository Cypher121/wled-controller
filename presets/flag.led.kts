import kotlin.math.ceil

meta {
    title = "Flag"

    mainDevice {
        minLength = 5
    }

    timing {
        refreshRate = 1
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