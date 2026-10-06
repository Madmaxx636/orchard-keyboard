package app.orchard.keyboard

data class Suggestion(val label: String, val text: String)

/** A small built-in word list, most frequent first. Enough for prefix completion in the suggestion bar. */
object Suggestions {
    private val words = (
        "the be to of and a in that have I it for not on with he as you do at this but his by from they we say her she or an will my one all would there their what so up out if about who get which go me when make can like time no just him know take people into year your good some could them see other than then now look only come its over think also back after use two how our work first well way even new want because any these give day most us is are was were been has had did said may more many much very still such through between both being should those before here where why while down same right too does under last never old great little own another off house tell ask need feel seem leave call keep let begin help show hear play run move live believe hold bring happen write provide sit stand lose pay meet include continue set learn change lead understand watch follow stop create speak read allow add spend grow open walk win offer remember love consider appear buy wait serve die send expect build stay fall cut reach kill remain thanks thank please sorry hello hey hi yes okay ok sure maybe tomorrow today tonight yesterday morning night home school family friend friends love really actually probably definitely already always often sometimes maybe soon later again together tonight message text phone call email number address meeting dinner lunch breakfast coffee weekend week month monday tuesday wednesday thursday friday saturday sunday happy glad excited tired busy ready late early awesome amazing beautiful wonderful terrible great nice perfect fine cool fun funny crazy easy hard difficult important different possible available interesting something anything everything nothing someone anyone everyone nobody somewhere anywhere everywhere nowhere whatever whenever wherever however although though without within around against during until since before above below across along among behind beside beyond inside outside toward upon please question answer problem issue idea plan project work job money price free store shop food drink water car drive road street city town country world life thing things place point part group company number system program story fact month lot right hand eye head face door room door game music movie video picture photo party birthday congratulations welcome goodbye"
        ).split(' ').filter { it.isNotBlank() }.distinctBy { it.lowercase() }

    fun forWord(word: String): List<Suggestion> {
        if (word.isEmpty()) {
            return listOf(Suggestion("I", "I"), Suggestion("The", "The"), Suggestion("I'm", "I'm"))
        }
        val lower = word.lowercase()
        val matches = words.asSequence()
            .filter { it.length > lower.length && it.startsWith(lower, ignoreCase = true) }
            .map { matchCase(word, it) }
            .take(2)
            .toList()
        val literal = Suggestion("\"$word\"", word)
        val out = mutableListOf(literal)
        // iOS puts the best completion in the middle slot.
        matches.forEach { out += Suggestion(it, it) }
        while (out.size < 3) out += Suggestion("", "")
        return if (matches.isNotEmpty()) listOf(out[0], out[1], out[2]) else out
    }

    private fun matchCase(typed: String, candidate: String): String = when {
        typed.length > 1 && typed.all { it.isUpperCase() } -> candidate.uppercase()
        typed.first().isUpperCase() -> candidate.replaceFirstChar { it.uppercase() }
        else -> candidate
    }
}
