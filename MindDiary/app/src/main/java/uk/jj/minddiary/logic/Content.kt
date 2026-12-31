// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.logic

/** The feelings wheel: seven families, each with a ring of feelings and two finer words for each. */
object Wheel {
    data class Leaf(val word: String, val finer: List<String>)
    data class Family(val id: String, val name: String, val leaves: List<Leaf>, val pleasant: Boolean)

    val families = listOf(
        Family("happy", "Happy", listOf(
            Leaf("Playful", listOf("Cheeky", "Light-hearted")),
            Leaf("Content", listOf("Joyful", "Free")),
            Leaf("Interested", listOf("Curious", "Inquisitive")),
            Leaf("Proud", listOf("Confident", "Successful")),
            Leaf("Peaceful", listOf("Relaxed", "Thankful")),
            Leaf("Loved", listOf("Valued", "Respected")),
            Leaf("Hopeful", listOf("Optimistic", "Inspired")),
        ), pleasant = true),
        Family("surprised", "Surprised", listOf(
            Leaf("Startled", listOf("Shocked", "Jumpy")),
            Leaf("Confused", listOf("Puzzled", "Unsure")),
            Leaf("Amazed", listOf("Astonished", "In awe")),
            Leaf("Excited", listOf("Eager", "Energetic")),
        ), pleasant = true),
        Family("drained", "Drained", listOf(
            Leaf("Tired", listOf("Sleepy", "Worn out")),
            Leaf("Stressed", listOf("Overwhelmed", "Out of control")),
            Leaf("Busy", listOf("Rushed", "Pressured")),
            Leaf("Bored", listOf("Flat", "Unmotivated")),
        ), pleasant = false),
        Family("fearful", "Fearful", listOf(
            Leaf("Scared", listOf("Frightened", "Panicky")),
            Leaf("Anxious", listOf("Worried", "On edge")),
            Leaf("Insecure", listOf("Inadequate", "Inferior")),
            Leaf("Weak", listOf("Helpless", "Powerless")),
            Leaf("Rejected", listOf("Excluded", "Left out")),
            Leaf("Threatened", listOf("Exposed", "Nervous")),
        ), pleasant = false),
        Family("angry", "Angry", listOf(
            Leaf("Let down", listOf("Betrayed", "Resentful")),
            Leaf("Humiliated", listOf("Disrespected", "Ridiculed")),
            Leaf("Bitter", listOf("Indignant", "Wronged")),
            Leaf("Mad", listOf("Furious", "Enraged")),
            Leaf("Irritated", listOf("Annoyed", "Frustrated")),
            Leaf("Distant", listOf("Withdrawn", "Numb")),
            Leaf("Critical", listOf("Sceptical", "Dismissive")),
        ), pleasant = false),
        Family("disgusted", "Disgusted", listOf(
            Leaf("Disapproving", listOf("Judgemental", "Embarrassed")),
            Leaf("Disappointed", listOf("Appalled", "Revolted")),
            Leaf("Awful", listOf("Nauseated", "Detestable")),
            Leaf("Repelled", listOf("Horrified", "Hesitant")),
        ), pleasant = false),
        Family("sad", "Sad", listOf(
            Leaf("Lonely", listOf("Isolated", "Abandoned")),
            Leaf("Vulnerable", listOf("Fragile", "Victimised")),
            Leaf("Despairing", listOf("Grieving", "Hopeless")),
            Leaf("Guilty", listOf("Ashamed", "Remorseful")),
            Leaf("Depressed", listOf("Empty", "Worthless")),
            Leaf("Hurt", listOf("Wounded", "Disheartened")),
        ), pleasant = false),
    )

    /** Every word on the wheel with the family it belongs to. */
    val allWords: List<Pair<String, String>> = families.flatMap { f -> f.leaves.flatMap { l -> listOf(l.word to f.id) + l.finer.map { it to f.id } } } +
        // The family names are feelings too ("Sad", "Angry"…), so they can be picked and searched like any other.
        families.map { it.name to it.id }

    fun familyOf(word: String): String? = allWords.firstOrNull { it.first.equals(word.trim(), ignoreCase = true) }?.second
    fun family(id: String): Family? = families.firstOrNull { it.id == id }
    fun isPleasant(familyId: String) = family(familyId)?.pleasant == true

    fun search(q: String): List<Pair<String, String>> {
        val t = q.trim().lowercase()
        if (t.isEmpty()) return emptyList()
        return allWords.filter { it.first.lowercase().startsWith(t) } + allWords.filter { !it.first.lowercase().startsWith(t) && t in it.first.lowercase() }
    }

    /** Short words used most often, shown first for speed. */
    val quick: List<Pair<String, String>> = listOf("Anxious", "Worried", "Sad", "Stressed", "Frustrated", "Lonely", "Guilty", "Scared", "Hurt", "Tired", "Relaxed", "Hopeful")
        .mapNotNull { w -> familyOf(w)?.let { w to it } }
}

object Body {
    /** Areas on the body map, with their places on a 100 x 200 figure. Back has no place on a front view, so it's a chip. */
    data class Area(val id: String, val name: String, val points: List<Pair<Float, Float>>)

    val areas = listOf(
        Area("head", "Head", listOf(50f to 15f)),
        Area("jaw", "Jaw and face", listOf(50f to 27f)),
        Area("throat", "Throat", listOf(50f to 39f)),
        Area("shoulders", "Shoulders", listOf(31f to 48f, 69f to 48f)),
        Area("chest", "Chest", listOf(50f to 60f)),
        Area("stomach", "Stomach", listOf(50f to 84f)),
        Area("arms", "Arms", listOf(22f to 74f, 78f to 74f)),
        Area("hands", "Hands", listOf(15f to 104f, 85f to 104f)),
        Area("legs", "Legs", listOf(40f to 150f, 60f to 150f)),
        Area("back", "Back", emptyList()),
    )

    val sensations = listOf(
        "Tight", "Tense", "Racing heart", "Short of breath", "Butterflies", "Sick", "Hot", "Sweaty", "Shaky",
        "Heavy", "Restless", "Exhausted", "Numb", "Lump in throat", "Headache", "Dizzy", "Can't settle", "Foggy head",
    )

    fun name(id: String) = areas.firstOrNull { it.id == id }?.name ?: id
}

object Behaviour {
    val urges = listOf(
        "Avoid it", "Leave or escape", "Stay in bed", "Pull away from people", "Snap at someone", "Seek reassurance",
        "Keep checking", "Go over it again and again", "Drink or use", "Comfort eat", "Scroll to switch off", "Cancel plans", "Give up",
    )

    /** Small, doable actions. Adding one helpful thing is easier than stopping an unhelpful one. */
    val helpful = listOf(
        "Go for a ten-minute walk", "Text or call someone I like", "Do one small job I've been putting off", "Get outside into daylight",
        "Make a drink and sit for five minutes", "Do something kind for someone", "Tidy one small space", "Put on a song I love",
        "Stretch or move my body", "Eat something nourishing", "Do the avoided thing for just five minutes", "Write down three things that went OK",
        "Breathe slowly for two minutes", "Shower and get dressed", "Step away from screens for half an hour",
    )
}

object Context {
    val tags = listOf("Work", "Home", "Family", "Partner", "Friends", "Money", "Health", "Social media", "Out and about", "Night-time", "On my own")
}

object Traps {
    data class Trap(val id: String, val name: String, val what: String, val example: String, val ask: String, val cues: List<String>)

    val all = listOf(
        Trap("fortune", "Fortune telling", "Predicting that things will go badly, as if it's already decided.", "\"I'll mess up the interview.\"",
            "Do I know this will happen, or am I guessing?", listOf("will go wrong", "going to go", "it'll be", "i'll mess", "won't work", "won't be able", "i'll fail", "i'll never", "is going to", "are going to", "won't like",
                "i'm going to", "i am going to", "going to get", "i'll get", "i'll be", "they'll", "will think", "will laugh", "will notice")),
        Trap("catastrophe", "Worst-case thinking", "Jumping to the most frightening outcome and treating it as likely.", "\"This headache must be something serious.\"",
            "What's the most likely outcome, rather than the worst?", listOf("disaster", "the worst", "catastroph", "can't cope", "couldn't cope", "end of the world", "something serious", "something terrible", "ruined", "awful")),
        Trap("mind", "Mind reading", "Assuming you know what other people are thinking about you.", "\"They think I'm boring.\"",
            "What do I actually know about what they think?", listOf("they think", "he thinks", "she thinks", "everyone thinks", "they'll think", "think i'm", "judging me", "hates me", "hate me", "laughing at me", "laugh at me", "annoyed with me", "fed up with me")),
        Trap("allnothing", "All-or-nothing", "Seeing things as total success or total failure, with nothing in between.", "\"If it isn't perfect, it's a failure.\"",
            "Is there a middle ground I'm missing?", listOf("completely", "totally", "perfect", "total failure", "complete failure", "entirely", "nothing good", "100%")),
        Trap("always", "Always and never", "Turning one event into a rule about everything.", "\"I always get it wrong.\"",
            "Is this really always, or just this time?", listOf("always", "never", "every time", "everyone", "nobody", "no one", "everything")),
        Trap("filter", "Negative filter", "Noticing only what went wrong and losing sight of the rest.", "\"The whole day was ruined by one comment.\"",
            "What went OK that I'm leaving out?", listOf("whole day", "all went wrong", "nothing went right", "only thing", "just focus on", "can't stop thinking about the")),
        Trap("discount", "Discounting the good", "Brushing aside things that went well as luck or not counting.", "\"They were only being polite.\"",
            "Would I let a friend brush this off?", listOf("only being polite", "just being nice", "just luck", "doesn't count", "anyone could", "was a fluke", "only because")),
        Trap("should", "Shoulds and musts", "Holding yourself to rigid rules that leave no room for being human.", "\"I should be coping better than this.\"",
            "Is this a rule or a preference? What would be kinder?", listOf("should", "shouldn't", "must", "mustn't", "have to", "ought to", "supposed to")),
        Trap("label", "Labelling", "Summing yourself up with one harsh word.", "\"I'm useless.\"",
            "Is one moment really the whole of me?", listOf("i'm useless", "i'm stupid", "i'm a failure", "i'm an idiot", "i'm pathetic", "i'm weak", "i'm boring", "i'm worthless", "i'm a mess", "loser", "i'm rubbish", "i'm a terrible", "i'm the worst")),
        Trap("feeling", "Feelings as facts", "Believing something is true because it feels true.", "\"I feel stupid, so I must be.\"",
            "Is this a feeling, or a fact I can point to?", listOf("i feel like", "it feels like", "i just know", "feels true", "i feel that", "i feel stupid", "i feel useless")),
        Trap("blame", "Taking the blame", "Holding yourself responsible for things that weren't fully in your control.", "\"It's my fault they're in a bad mood.\"",
            "What else played a part, apart from me?", listOf("my fault", "because of me", "i caused", "i ruined", "i made them", "blame myself")),
        Trap("magnify", "Blowing it up", "Making a problem bigger than it is, or making your strengths smaller.", "\"One mistake and everyone will remember it.\"",
            "How big will this seem in a month?", listOf("huge", "massive", "big deal", "so bad", "can't stand", "unbearable", "the end")),
    )

    fun name(id: String) = all.firstOrNull { it.id == id }?.name ?: id
    fun get(id: String) = all.firstOrNull { it.id == id }

    /** Traps that the words of a thought hint at, best match first. Suggestions only: the person decides. */
    fun suggest(text: String): List<String> {
        val t = " " + text.lowercase().replace('’', '\'') + " "
        if (t.isBlank()) return emptyList()
        return all.map { trap -> trap.id to trap.cues.count { cue -> Regex("(^|[^a-z])" + Regex.escape(cue)).containsMatchIn(t) } }
            .filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
    }
}

object Prompts {
    val against = listOf(
        "What would I say to a friend who had this thought?",
        "Have there been times when this wasn't true?",
        "What's the most likely outcome, rather than the worst?",
        "If it did happen, how would I cope?",
        "Will this matter in a month? In a year?",
        "What would someone who cares about me say?",
        "Am I confusing a thought with a fact?",
        "What am I leaving out because it doesn't fit?",
    )
    val forIt = listOf(
        "What facts, not feelings, back this thought up?",
        "What did I see or hear that led to it?",
    )
    val balancedStarters = listOf("Even though", "It's possible that", "The evidence shows", "Even if it happens, I can", "A kinder way to see it is")
}

/** When writing helps most, in the words of the person's own CBT notes. */
object WhenToWrite {
    val triggers = listOf(
        "You feel low or anxious at 7 out of 10 or more.",
        "You feel like acting in an unhelpful way, or avoiding something that would help.",
        "You notice distressing changes in your body or mind.",
    )
    val reminders = listOf(
        "It's easier to add a positive behaviour than to stop a negative one.",
        "Before trying to make things better, stop making things worse.",
    )
}

object Banners {
    val lines = listOf(
        "Just because I think something doesn't make it true.",
        "A thought is a guess, not a fact.",
        "Feelings are real. They aren't always right.",
        "You can notice a thought without obeying it.",
        "Writing it down turns a storm into a sentence.",
        "Most of what we fear never arrives.",
    )
    fun forDay(epochDay: Long) = lines[(Math.floorMod(epochDay, lines.size.toLong())).toInt()]
}

object Help {
    data class Line(val name: String, val detail: String, val action: String, val number: String)

    val lines = listOf(
        Line("Samaritans", "Free, any time, day or night. You can talk about anything.", "call", "116123"),
        Line("NHS 111, option 2", "Urgent mental health help in England, 24 hours a day.", "call", "111"),
        Line("Shout", "Free 24/7 text support. Text SHOUT.", "text", "85258"),
        Line("999", "If you or someone else is in immediate danger.", "call", "999"),
    )

    /** Outside the UK the local emergency number comes first, and the UK's own isn't shown. */
    fun linesFor(country: String): List<Line> = if (Emergency.isUk(country)) lines
        else listOf(Line("Emergency services", "If you or someone else is in immediate danger where you are.", "call", Emergency.numberFor(country))) + lines.filter { it.number != "999" }
}

/** Telling thoughts and feelings apart, a core CBT skill. */
object ThoughtOrFeeling {
    private val starts = listOf("i feel that", "i feel like", "feel that", "feel like", "feeling that", "feeling like", "that ", "like ", "as if", "as though")

    /** True when something typed as a feeling reads more like a thought. */
    fun looksLikeThought(text: String): Boolean {
        val t = text.trim().lowercase()
        if (t.isEmpty()) return false
        if (starts.any { t.startsWith(it) }) return true
        if (Wheel.familyOf(t) != null) return false
        return t.split(Regex("\\s+")).size > 3
    }

    /** True when a thought starts "I feel that…" — still a thought, just dressed as a feeling. */
    fun thoughtDressedAsFeeling(text: String): Boolean {
        val t = text.trim().lowercase()
        return t.startsWith("i feel that") || t.startsWith("i feel like") || t.startsWith("i feel as if") || t.startsWith("i feel as though")
    }

    /** Strips "I feel that / like" so the thought reads as what it is. */
    fun asThought(text: String): String {
        val t = text.trim()
        val r = Regex("^((i )?(feel|feeling)\\s+)?((that|like|as if|as though)\\s+)?", RegexOption.IGNORE_CASE)
        val s = t.replace(r, "")
        return s.replaceFirstChar { it.uppercase() }
    }
}
