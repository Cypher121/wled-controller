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
        Color.ORANGE
    }
}
