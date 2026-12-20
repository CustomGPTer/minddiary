// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.logic

/** Short lessons, written for Mind Diary, each built on established CBT ideas. */
object Lessons {
    data class Part(val title: String, val body: String)
    data class Lesson(val id: String, val title: String, val sub: String, val minutes: Int, val family: String, val parts: List<Part>, val tryIt: String, val example: Pair<String, String>? = null)

    /** The first lesson has its own interactive screen. */
    const val FIRST = "thinking-feeling"

    val all = listOf(
        Lesson(FIRST, "How thoughts shape feelings", "The idea at the heart of CBT", 5, "fearful", emptyList(), ""),
        Lesson(
            "catching", "Catching automatic thoughts", "Noticing the quick thoughts behind a feeling", 4, "surprised",
            listOf(
                Part("What they're like", "Automatic thoughts are fast, believable and often in shorthand: \"Here we go again\", \"Typical\", or just a picture in your mind of something going wrong. Because they feel like facts, we rarely stop to look at them."),
                Part("The signal to look", "The best clue is a change in how you feel. When your mood drops, your chest tightens or you suddenly want to escape, something has usually just gone through your mind."),
                Part("Questions that help", "Ask yourself: What was just going through my mind? What am I afraid might happen? What does this say about me, other people or the future? What picture did I see?"),
                Part("The hot thought", "Often several thoughts arrive at once. The \"hot thought\" is the one carrying the most feeling. It's the one worth working on, because shifting it shifts the feeling most."),
            ),
            "Next time your feeling jumps, open a Quick thought within a few minutes and write exactly what went through your mind, word for word.",
        ),
        Lesson(
            "traps", "Thinking traps", "Shortcuts every mind takes when upset", 3, "angry",
            listOf(
                Part("Everyone has them", "When we're low, anxious or tired, the mind takes shortcuts. It predicts the worst, reads other people's minds, or sums us up in one harsh word. These are called thinking traps, or unhelpful thinking styles."),
                Part("Naming creates distance", "You don't need to argue with a trap to loosen it. Simply noticing \"That's fortune telling again\" puts a little space between you and the thought."),
                Part("Patterns over time", "Most people find they fall into the same two or three traps again and again. Your Insights show which ones you spot most, so you can catch them sooner."),
            ),
            "In your next Deep dive, look at the suggested traps and pick the one that fits best. Then read about it in the Thinking traps list.",
        ),
        Lesson(
            "evidence", "Weighing the evidence", "Being a fair judge of your own thoughts", 4, "drained",
            listOf(
                Part("Facts, not feelings", "A feeling isn't evidence on its own. Feeling stupid doesn't make you stupid. Evidence is something you could point to: what was said, what happened, what has happened before."),
                Part("Both sides", "A fair judge hears both sides. It's fine if some evidence supports the thought; that's honest. The aim isn't to win, it's to see the whole picture."),
                Part("When you're stuck", "Try: What would I say to a friend with this thought? Have there been times when it wasn't true? What would someone who cares about me point out? Am I leaving anything out because it doesn't fit?"),
            ),
            "Take one entry from your diary and add one more piece of evidence that doesn't fit the thought.",
            example = "\"I always mess things up.\"" to "Doesn't fit: I finished the report on time last week. My manager thanked me on Monday. I made one mistake today, not every day.",
        ),
        Lesson(
            "balanced", "Balanced, not positive", "Why a fairer thought works better than a cheerful one", 3, "happy",
            listOf(
                Part("Why positive thinking bounces off", "If you're convinced you'll fail, telling yourself \"I'll be brilliant!\" rarely sticks: part of you doesn't believe it. A balanced thought aims to be believable, not upbeat."),
                Part("What a good one sounds like", "It takes in all the evidence, it's specific, and it's kind. Often it starts with \"Even though…\" or \"It's possible that…\"."),
                Part("Check how much you believe it", "After writing a balanced thought, notice how much you now believe the original thought. A shift from 90% to 60% is a real change, even if it doesn't feel dramatic."),
            ),
            "Look at one of your coping cards. Is it believable to you today? If not, rewrite it until it is.",
            example = "\"Nobody likes me.\"" to "Balanced: \"Some people I've met recently haven't been very friendly, but Sam messaged me yesterday and my sister rings every week. Some people do like me.\"",
        ),
        Lesson(
            "predictions", "Testing your predictions", "Checking fears against what really happens", 4, "fearful",
            listOf(
                Part("Anxiety predicts", "Anxious thoughts are often predictions: \"I'll freeze\", \"They'll laugh\", \"It'll be a disaster\". They feel certain, but they're guesses about the future."),
                Part("The only way to know", "The most convincing evidence is what actually happens. Writing a fear down, then checking later, builds a record your mind can't argue with. Research with people who worry a lot has found that most of their worries didn't come true."),
                Part("And when they do", "Sometimes a fear does come true. Then it's worth noticing how bad it really was compared with what you expected, and how you coped. Usually it's less bad, and we cope better, than predicted."),
                Part("Experiments", "You can test a prediction on purpose: do the thing you fear in a small way, without your usual safety habits, and see what happens. Your Prediction step is a simple version of this."),
            ),
            "At the end of your next Deep dive, write down one thing you're afraid will happen, and check it when Today asks.",
        ),
        Lesson(
            "doing", "Doing and mood", "Why action often comes before motivation", 4, "surprised",
            listOf(
                Part("The low-mood cycle", "When we feel low we do less: we cancel plans, stay in, stop the things we used to enjoy. That makes sense, but it means fewer good moments, which lowers mood further."),
                Part("Action first", "Waiting to feel like it can mean waiting a long time. Doing something small first, then noticing how you feel, often works better. This is called behavioural activation, and it's one of the best-supported parts of CBT for depression."),
                Part("Add something small", "It's easier to add a positive behaviour than to stop a negative one. Pick something tiny: a ten-minute walk, a message to a friend, one small job."),
                Part("Stop making it worse", "Before trying to make things better, stop making things worse. Notice the habits that feel like relief but keep you stuck, such as drinking more, staying in bed or avoiding everyone."),
            ),
            "Choose one action from Helpful actions and do it today, even if you don't feel like it. Then tick it off.",
        ),
        Lesson(
            "body", "Your body and feelings", "Understanding the body's alarm", 3, "drained",
            listOf(
                Part("The alarm system", "When we feel threatened, the body prepares to fight or run: the heart speeds up, breathing quickens, muscles tense and the stomach churns. It's uncomfortable, but it's the body doing its job."),
                Part("False alarms", "Thoughts alone can set off the alarm. Noticing \"This is my alarm, not danger\" can stop the feelings feeding the thoughts."),
                Part("Settling it", "Breathing out slowly, a little longer than you breathe in, helps tell the body the danger has passed. So does moving, and putting your attention on what's around you."),
                Part("A sensible check", "If you have new, unexplained or worrying physical symptoms, see your GP. Noticing body sensations in your diary is not a medical check."),
            ),
            "In your next Thought record, mark where you felt it on the body map. Over time your Insights will show where you hold stress.",
        ),
        Lesson(
            "kindness", "Being kinder to yourself", "Talking to yourself as you would to a friend", 3, "happy",
            listOf(
                Part("The double standard", "Many of us speak to ourselves in ways we'd never speak to a friend. \"You idiot\" would sound cruel said to someone else."),
                Part("Ask the friend question", "When a harsh thought comes, ask: What would I say to a friend in exactly this situation? Then try saying it to yourself."),
                Part("Kind isn't soft", "Being kind to yourself doesn't mean letting yourself off. People who treat their mistakes kindly tend to learn from them more, not less, because they're not busy defending against shame."),
            ),
            "Write a coping card in the words you'd use with a good friend who was struggling.",
        ),
        Lesson(
            "setbacks", "When it's hard again", "Setbacks are part of getting better", 3, "sad",
            listOf(
                Part("Not back to square one", "Progress is rarely a straight line. A bad week doesn't wipe out what you've learned: the skills are still there, even when they're harder to reach."),
                Part("Early warning signs", "Look back at your diary for the signs that things are slipping: sleeping badly, cancelling plans, certain thoughts returning. Spotting them early makes them easier to turn around."),
                Part("Your plan", "Have a short plan for hard times: one coping card to read, one small action to take, and one person to talk to. And if things feel too much, the help lines are always in Tools."),
            ),
            "Look through your Wins and evidence. Write the one that would help most on a hard day as a coping card, and make it a favourite.",
        ),
    )

    fun get(id: String) = all.firstOrNull { it.id == id }
}
