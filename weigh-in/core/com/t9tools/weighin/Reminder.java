package com.t9tools.weighin;

/**
 * The words of the daily reminder. One a day in this order, so each comes back only after the other 49. They never mention
 * a weight, because they can show on the lock screen, and never scold, because a missed day really is fine.
 */
final class Reminder {
    static final String[][] ALL = {
        {"Ready when you are", "Your scale is waiting whenever you have a minute."},
        {"One small step", "Literally! Step on, type it in, and carry on with your day."},
        {"Just a number", "It can't measure your kindness, your humour or your worth. It's only a bit of information."},
        {"A minute for you", "You look after plenty of things. This one is for you."},
        {"Good to see you", "Fancy a quick weigh-in? It takes less time than making toast."},
        {"Up or down, it's useful", "Every weigh-in makes your trend a little clearer, whichever way it goes."},
        {"No pressure", "If today's a good day for it, hop on. If not, there's always tomorrow."},
        {"Your trend says hello", "It would love one more dot to work with."},
        {"Little habits, big picture", "One weigh-in doesn't say much. A few weeks of them tell a story."},
        {"Shoes off, step on", "That's the whole job. You've got this."},
        {"Bodies change every day", "Water, salt and sleep all move the scale. That's normal, and your trend smooths it out."},
        {"Be curious", "No judging, just noticing. What does the scale say today?"},
        {"Showing up counts", "Not the number, just the showing up. That's the part you control."},
        {"A quick hello", "Your scale is a good listener, and it keeps secrets. So do I."},
        {"Same time, same place", "Weighing in around the same time each day keeps things fair. Is now good?"},
        {"You're doing better than you think", "Checking in with yourself takes some courage. Well done for that."},
        {"Ten seconds", "That's about how long it takes. Then it's done for the day."},
        {"Be kind to yourself", "Whatever it says, talk to yourself like you'd talk to a good friend."},
        {"One more dot", "Your chart is ready for today's. Want to add it?"},
        {"Start where you are", "Today's number is simply today's starting point. Nothing more."},
        {"Take a breath first", "In, out, and step on. It's only a quick check-in."},
        {"Your future self will thank you", "Looking back at your chart feels good. Today can be part of it."},
        {"It's okay to have off days", "They're part of every chart. Step on anyway, if you feel up to it."},
        {"Quick check-in?", "Step on, type it, press OK. All done."},
        {"Slow is still moving", "Steady beats perfect. Today's weigh-in is one more steady step."},
        {"The scale misses you", "It doesn't get many visitors. Got a second to stop by?"},
        {"Think weeks, not days", "One day is a tiny piece of the picture. Add yours and let the trend do the thinking."},
        {"You make the rules", "This is your journey and your pace. A weigh-in just helps you see the road."},
        {"A tiny win is waiting", "Weigh in, and you've already done something good for yourself today."},
        {"Nothing to prove", "You don't have to earn a weigh-in. Come exactly as you are."},
        {"Hop on, hop off", "No drama, no fuss. Just a quick dot on the chart."},
        {"Proud of you", "For caring about your health, on easy days and hard ones too."},
        {"Yesterday is done", "Big dinner or missed walk, it doesn't matter now. Today is a fresh dot."},
        {"Got a minute?", "Now could be a nice quiet moment for your weigh-in."},
        {"Facts, not feelings", "The scale shares one fact. You get to decide how to feel about it."},
        {"Keep it simple", "No planning and no overthinking. Just step on and see."},
        {"You've got good company", "Lots of people take a deep breath before they step on. You're not the only one."},
        {"Every chart has bumps", "They show that it's real. Add today's, bump or not."},
        {"Something steady", "Some days are a lot. A small routine can be a nice thing to come back to."},
        {"Water weight is sneaky", "It comes and goes for no good reason. Don't let it bother you, just log it and move on."},
        {"Come as you are", "Messy hair and sleepy eyes welcome. The scale won't mind."},
        {"It all adds up", "One quick weigh-in at a time, you're learning how your body works."},
        {"A gentle nudge", "Emphasis on gentle. Weigh in if it suits you today."},
        {"You're more than a number", "Much more. The number just helps with the map."},
        {"Been a while?", "Even if it has, you're welcome back any time. Your chart picks up right where you are."},
        {"High five", "That's for sticking with this. Ready to add today's dot?"},
        {"Let's take a peek", "Whatever it shows, you'll know a little more than you did a minute ago."},
        {"Good things take time", "And a bit of patience. Today's weigh-in is a small part of something bigger."},
        {"Celebrate the small stuff", "Remembering to weigh in counts. So does a glass of water. So does resting."},
        {"Here for you", "No streaks to break and nothing to catch up on. Just today, if you'd like."}};

    /** {title, text}, or null when today's weigh-in is already in and there's nothing to remind anyone about. */
    static String[] text(Store s, int today) { return s.kg.containsKey(today) ? null : ALL[Dates.mod(today, ALL.length)]; }
    static String clock(int m) { int h = m / 60; return (h + 11) % 12 + 1 + (m % 60 < 10 ? ":0" : ":") + m % 60 + (h < 12 ? " am" : " pm"); }
}
