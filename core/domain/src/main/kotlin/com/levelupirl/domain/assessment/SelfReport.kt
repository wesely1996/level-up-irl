package com.levelupirl.domain.assessment

/** Self-report statements (1–5 agreement). Reverse-coded items reduce response bias. */
internal object SelfReport {
    val expression = listOf(
        Statement("I find it easy to put my thoughts into words."),
        Statement("I enjoy sharing my ideas through writing, art, music or speech."),
        Statement("I often struggle to explain what I mean.", reverse = true),
        Statement("People usually understand what I'm trying to say."),
        Statement("I keep my opinions to myself even when I'd like to share them.", reverse = true),
    )

    val social = listOf(
        Statement("I feel comfortable starting a conversation with someone new."),
        Statement("I enjoy being part of a group discussion."),
        Statement("I avoid situations where I'd have to meet new people.", reverse = true),
        Statement("I can speak up when I disagree with a group."),
        Statement("I feel anxious when I'm the center of attention.", reverse = true),
    )

    val awareness = listOf(
        Statement("I can usually name the emotion I'm feeling."),
        Statement("I notice how my mood affects my decisions."),
        Statement("My feelings often take me by surprise.", reverse = true),
        Statement("I know my strengths and weaknesses well."),
        Statement("I rarely think about why I react the way I do.", reverse = true),
    )
}
