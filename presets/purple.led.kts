meta {
    title = "Blue-Purple Gradient"

    mainDevice {
        minLength = 8
    }

    timing {
        refreshRate = 60
        timestampUnit = MILLISECONDS
    }
}

segments {
    eachDevice { groupBy { 0 } }
}

lights {
    eachSegment {
        val length = last.x - first.x + 1
        val segmentLength = length / 8
        val offset = length * time / 10_000.0
        val offsetX = x + offset

        val factor = (offsetX % segmentLength) / segmentLength.toDouble()

        val (colorA, colorB) = if (offsetX / segmentLength % 2 < 1) {
            Color(18, 10, 143) to Color.MAGENTA
        } else {
            Color.MAGENTA to Color(18, 10, 143)
        }

        blend(blend(colorA, colorB, factor), Color.BLACK, 0.4)
    }
}
