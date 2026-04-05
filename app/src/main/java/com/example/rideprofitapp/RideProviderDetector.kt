package com.example.rideprofitapp

fun detectRideProvider(text: String): RideProvider {
    val normalized = text.lowercase()

    val hasLei = normalized.contains("lei")
    val hasRon = normalized.contains("ron")

    val hasPickupPattern = Regex("""\d+\s*min.*\d+(?:[.,]\d+)?\s*km""")
        .containsMatchIn(normalized)

    val hasTripPattern = Regex("""curs[aă].*\d+\s*min.*\d+(?:[.,]\d+)?""")
        .containsMatchIn(normalized)

    return when {
        // Uber are "Cursă:"
        hasTripPattern || hasRon -> RideProvider.UBER

        // Bolt are lei + pickup dar fără cursă
        hasLei && hasPickupPattern -> RideProvider.BOLT

        else -> RideProvider.UNKNOWN
    }
}