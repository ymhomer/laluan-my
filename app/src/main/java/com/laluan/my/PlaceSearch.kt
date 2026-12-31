package com.laluan.my

import java.util.Locale

internal object PlaceSearch {
    private val aliases = mapOf(
        "jln" to "jalan", "lrg" to "lorong", "lor" to "lorong",
        "tmn" to "taman", "bdr" to "bandar", "kg" to "kampung",
        "kpg" to "kampung", "pers" to "persiaran", "p'siaran" to "persiaran",
        "lbh" to "lebuh", "bt" to "batu"
    )
    private val numberLabels = setOf("lot", "no", "nombor", "number", "unit")
    private val generic = setOf("jalan", "lorong", "persiaran", "taman", "bandar", "kampung", "lebuh", "malaysia")
    private val roadWords = setOf("jalan","lorong","persiaran","lebuh","lebuh raya","lebuhraya")

    private fun words(value: String): List<String> =
        value.lowercase(Locale.ROOT).replace("p'siaran","persiaran").replace(Regex("(?<=\\d)\\s*/\\s*(?=\\d)"),"/")
            .split(Regex("[^\\p{L}\\p{N}/-]+|(?<!\\d)-|-(?!\\d)")).filter { it.isNotEmpty() }
            .map { aliases[it] ?: it }

    private fun queryWords(value: String): List<String> {
        val tokens = words(value)
        return tokens.filterIndexed { index, token ->
            token != "malaysia" && !(token in numberLabels && tokens.getOrNull(index+1)?.firstOrNull()?.isDigit()==true)
        }
    }

    fun normalizedQuery(query: String): String = queryWords(query).joinToString(" ")

    /** Find a postcode at the end of an address; a leading five-digit lot number is not a postcode. */
    fun postcode(query: String): String? {
        val tokens = words(query)
        val road = tokens.indexOfFirst { it in roadWords }
        return tokens.withIndex().lastOrNull { (index, token) ->
            token.length == 5 && token.all(Char::isDigit) &&
                tokens.getOrNull(index-1) !in numberLabels && index > road && index > 0
        }?.value
    }

    data class Address(val street: String, val house: String?, val postcode: String?, val city: String?, val district:String?=null,val state:String?=null)

    private val states=listOf("negeri sembilan","pulau pinang","kuala lumpur","selangor","johor","perak","penang","melaka","pahang","kedah","perlis","sabah","sarawak","kelantan","terengganu","putrajaya","labuan")
    fun key(a:Address)=listOf(a.house,a.street,a.district,a.postcode,a.city,a.state).joinToString("|"){it.orEmpty()}
    fun address(query: String): Address? {
        val tokens = words(query)
        val roadIndex = tokens.indexOfFirst { it in roadWords }
        if (roadIndex < 0) return null
        val house = tokens.take(roadIndex).lastOrNull { it.firstOrNull()?.isDigit() == true }
        val postal = postcode(query)
        val roadSegment = query.split(',').firstOrNull { segment -> words(segment).any { it in roadWords } } ?: query
        val normalized = words(roadSegment)
        val start = normalized.indexOfFirst { it in roadWords }
        val streetEnd = (start+1 until normalized.size).firstOrNull{
            normalized[it]==postal || normalized[it] in setOf("taman","bandar","kampung","seksyen")
        }?:normalized.size
        // A numbered street may be followed by a city without a separating comma.
        val end=(start+3 until streetEnd).firstOrNull{
            normalized[it-1].firstOrNull()?.isDigit()==true && normalized[it].firstOrNull()?.isLetter()==true
        }?:streetEnd
        val street = normalized.subList(start, end).joinToString(" ")
        if (street.length < 7) return null
        val tail=tokens.drop(roadIndex+end-start)
        val region=states.firstOrNull{tail.joinToString(" ").removeSuffix(" malaysia").endsWith(" "+it) || tail.joinToString(" ").removeSuffix(" malaysia")==it}
        val rest=tail.filterNot{it=="malaysia"}.dropLast(region?.split(" ")?.size?:0)
        val district=rest.takeWhile{it!=postal}.takeIf{it.firstOrNull() in setOf("taman","bandar","kampung","seksyen")}
        val city=(if(postal!=null && rest.lastOrNull()!=postal)rest.drop(rest.indexOf(postal)+1)
            else if(district==null)rest.takeWhile{it!=postal} else emptyList())
            .joinToString(" ").ifBlank{null}
        return Address(street,house,postal,city,district?.joinToString(" "),region)
    }

    /**
     * Exact name, complete address, spelling suggestion, or a labelled road-only fallback.
     * A conflicting postcode or house number must not become a complete address match.
     */
    fun match(query: String, name: String, detail: String, kind: String = "", house: String = "", postal: String = ""): Int? {
        val queryWords = queryWords(query)
        if (queryWords.isEmpty()) return null
        val nameWords = words(name)
        val candidateWords = nameWords + words(detail) + words(house) + words(postal)
        val expectedPostal = postcode(query)
        if (expectedPostal != null && postal.isNotBlank() && expectedPostal != postal) return null
        val request=address(query)
        val expectedHouse = request?.house
        if(request!=null){
            val road=words(request.street)
            val index=candidateWords.windowed(road.size).indexOfFirst{it==road}
            if(index<0)return null
            if(kind=="Road"){
                if(nameWords!=road)return null
                val locality=words(detail)
                if(listOfNotNull(request.city,request.district).any{part->
                        val tokens=words(part)
                        tokens.isNotEmpty() && locality.windowed(tokens.size).none{it==tokens}
                    })return null
                if(expectedPostal!=null && locality.any{it.length==5 && it.all(Char::isDigit) && it!=expectedPostal})return null
            }
            if(request.state!=null && !words(detail).containsAll(words(request.state)))return null
            if(kind!="Road" && candidateWords.getOrNull(index+road.size)?.firstOrNull()?.isDigit()==true &&
                index+road.size<nameWords.size)return null
            if(expectedHouse!=null){
                if(kind=="Road" && house.isBlank())return 3
                if(house.trim().lowercase(Locale.ROOT)!=expectedHouse)return null
                if(expectedPostal!=null && postal!=expectedPostal)return null
                if(listOfNotNull(request.city,request.district,request.state).any{part->!candidateWords.containsAll(words(part))})return null
                return 1
            }
        }
        if (expectedHouse != null && house.isNotBlank() && expectedHouse !in words(house)) return null
        if (queryWords == nameWords || (expectedPostal != null && postal == expectedPostal && queryWords.filterNot { it == expectedPostal } == nameWords)) return 0
        if (queryWords.all { term -> candidateWords.any { it == term || (term.length >= 3 && term.none(Char::isDigit) && it.startsWith(term)) } }) return 1

        val unmatched = queryWords.filterNot { it in candidateWords }
        if (unmatched.size == 1) {
            val term = unmatched.single()
            if (term.length >= 5 && term.none(Char::isDigit) && candidateWords.any { it.length >= 5 && it.none(Char::isDigit) && oneEdit(term, it) }) return 2
        }

        // An unindexed lot or neighborhood may still have a road candidate. Only
        // accept a complete road name as a contiguous phrase, never generic tokens.
        if (kind == "Road" && nameWords.firstOrNull() in roadWords && nameWords.any { it !in generic && it.length >= 3 } &&
            queryWords.windowed(nameWords.size).any { it == nameWords }) {
            // Keep conflicting numeric road suffixes out of the fallback.
            val parsed = address(query)
            val roadTokens = parsed?.street?.let(::words).orEmpty()
            val extra = roadTokens.drop(nameWords.size)
            if (extra.firstOrNull()?.firstOrNull()?.isDigit() == true) return null
            return 3
        }
        return null
    }

    private fun oneEdit(a: String, b: String): Boolean {
        if (kotlin.math.abs(a.length - b.length) > 1) return false
        val shorter = if (a.length <= b.length) a else b
        val longer = if (a.length <= b.length) b else a
        var i = 0
        var j = 0
        var edits = 0
        while (i < shorter.length && j < longer.length) {
            if (shorter[i] == longer[j]) { i++; j++; continue }
            edits++
            if (edits > 1) return false
            if (shorter.length == longer.length) i++
            j++
        }
        return edits + longer.length - j <= 1
    }
}
