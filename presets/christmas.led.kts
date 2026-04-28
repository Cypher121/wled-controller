meta {
    title = "Christmas"

    mainDevice {
        minLength = 8
    }

    timing {
        refreshRate = 4
        timestampUnit = MILLISECONDS
    }
}

segments {
    eachDevice {
        groupBy { x / 2 % 4 } // 4 groups of 2, repeating
    }
}

lights {
    val offset = (time / 500).toInt() % 4
    val colors = listOf(Color.RED, Color.GREEN, Color.YELLOW, Color.BLUE)

    for (s in 0..3) {
        segment(s) {
            colors[(s + offset) % 4]
        }
    }
}