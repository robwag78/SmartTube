package com.liskovsoft.smartyoutubetv2.common.app.models.data;

import java.util.regex.Pattern;

/** Classifies titles for the first Smart Groups trial. */
public enum TubeFlowVideoKind {
    HIGHLIGHT, INTERVIEW, PRESS_CONFERENCE, OTHER;

    private static final Pattern PRESS = wordPattern(
            "pressekonferenz(?:en)?|press conference(?:s)?|media availability|pressegespräch(?:e)?");
    private static final Pattern TALK = wordPattern(
            "interview(?:s)?|pressegespräch(?:e)?|post[- ]game reaction(?:s)?");
    private static final Pattern CLIP = wordPattern(
            "highlight(?:s)?|spielzusammenfassung(?:en)?|zusammenfassung(?:en)?|recap(?:s)?");

    public static TubeFlowVideoKind fromTitle(String title) {
        if (title == null || title.isEmpty()) {
            return OTHER;
        }
        if (PRESS.matcher(title).find()) {
            return PRESS_CONFERENCE;
        }
        if (TALK.matcher(title).find()) {
            return INTERVIEW;
        }
        return CLIP.matcher(title).find() ? HIGHLIGHT : OTHER;
    }

    private static Pattern wordPattern(String terms) {
        return Pattern.compile("(?<![\\p{L}\\p{N}])(?:" + terms + ")(?![\\p{L}\\p{N}])",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }
}
