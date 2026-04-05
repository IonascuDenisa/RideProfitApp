package com.example.rideprofitapp

fun looksLikeBoltOffer(text: String): Boolean {
    val normalized = text.lowercase()
    return normalized.contains("lei") &&
            normalized.contains("min") &&
            normalized.contains("km") &&
            (normalized.contains("bolt") || normalized.contains("numerar"))
}

fun parseBoltRideOffer(text: String): BoltRideOffer {
    val normalizedText = text
        .replace("•", " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    val fareRegex = Regex("""(\d+(?:[.,]\d+)?)\s*lei""", RegexOption.IGNORE_CASE)
    val pickupRegex = Regex("""(\d+)\s*min\s*(?:[•\-.]?\s*)?(\d+(?:[.,]\d+)?)\s*km""", RegexOption.IGNORE_CASE)

    val fare = fareRegex.find(normalizedText)
        ?.groupValues?.getOrNull(1)
        ?.replace(",", ".")
        ?.toDoubleOrNull()

    val pickupMatch = pickupRegex.find(normalizedText)
    val pickupMinutes = pickupMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
    val pickupKm = pickupMatch?.groupValues?.getOrNull(2)
        ?.replace(",", ".")
        ?.toDoubleOrNull()

    val lines = text
        .lines()
        .map { cleanupLine(it) }
        .filter { it.isNotBlank() }

    val pickupLineIndex = lines.indexOfFirst { line ->
        val l = line.lowercase()
        l.contains("min") && l.contains("km")
    }

    val tailLines = if (pickupLineIndex >= 0) {
        lines.drop(pickupLineIndex + 1)
    } else {
        emptyList()
    }

    val addressBlocks = extractTwoAddressBlocks(tailLines)

    return BoltRideOffer(
        fareLei = fare,
        pickupMinutes = pickupMinutes,
        pickupKm = pickupKm,
        pickupAddress = addressBlocks.getOrNull(0),
        destinationAddress = addressBlocks.getOrNull(1)
    )
}

private fun extractTwoAddressBlocks(lines: List<String>): List<String> {
    val result = mutableListOf<String>()
    var index = 0

    while (index < lines.size && result.size < 2) {
        val line = lines[index]

        if (!looksLikeAddressStart(line)) {
            index++
            continue
        }

        val block = mutableListOf<String>()
        block.add(line)

        var nextIndex = index + 1

        while (nextIndex < lines.size) {
            val nextLine = lines[nextIndex]

            if (looksLikeAddressStart(nextLine) && addressBlockHasNumber(block)) {
                break
            }

            if (!looksLikeAddressContinuation(nextLine)) {
                break
            }

            block.add(nextLine)

            if (addressBlockHasNumber(block) && block.size >= 2) {
                break
            }

            nextIndex++
        }

        result.add(joinAddressLines(block))
        index = nextIndex + 1
    }

    return result
}

private fun looksLikeAddressStart(line: String): Boolean {
    val lower = line.lowercase()

    return lower.startsWith("strada") ||
            lower.startsWith("bulevard") ||
            lower.startsWith("bd") ||
            lower.startsWith("calea") ||
            lower.startsWith("aleea") ||
            lower.startsWith("sos") ||
            lower.startsWith("șoseaua") ||
            lower.startsWith("soseaua") ||
            lower.startsWith("drum") ||
            lower.startsWith("intrarea") ||
            lower.startsWith("piața") ||
            lower.startsWith("piata")
}

private fun looksLikeAddressContinuation(line: String): Boolean {
    val cleaned = line.trim()

    val hasOnlyAllowedChars = Regex("""^[A-Za-zĂÂÎȘȚăâîșț0-9,\- ]+$""").matches(cleaned)
    val hasNumber = Regex("""\b\d+[A-Za-z]?\b""").containsMatchIn(cleaned)
    val hasPostalCode = Regex("""\b\d{5,6}\b""").containsMatchIn(cleaned)

    return hasOnlyAllowedChars || hasNumber || hasPostalCode
}

private fun addressBlockHasNumber(lines: List<String>): Boolean {
    val joined = lines.joinToString(" ")
    return Regex("""\b\d+[A-Za-z]?\b""").containsMatchIn(joined)
}

private fun joinAddressLines(lines: List<String>): String {
    return lines
        .map { it.trim().trim(',') }
        .filter { it.isNotBlank() }
        .joinToString(" ")
        .replace(Regex("\\s+"), " ")
        .trim()
}

private fun cleanupLine(line: String): String {
    return line
        .replace(Regex("\\s+"), " ")
        .trim()
}