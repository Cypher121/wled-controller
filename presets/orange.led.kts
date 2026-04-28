import java.awt.color.ColorSpace

meta {
    title = "Orange?"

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
        blend(
            Color.decode("#FFBF00"),
            Color.BLACK,
            0.4
        )
    }
}
