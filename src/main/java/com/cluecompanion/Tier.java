package com.cluecompanion;

import java.awt.Color;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;

enum Tier
{
    BEGINNER("Beginner", 0xb7a183, ItemID.TRAIL_CLUE_BEGINNER, ItemID.LEAGUE_CLUE_BOX_BEGINNER, ItemID.TRAIL_REWARD_CASKET_BEGINNER,
        VarbitID.SCROLL_CASE_BEGINNER_MINOR, VarbitID.SCROLL_CASE_BEGINNER_MAJOR, ItemID.SCROLL_CASE_BEGINNER_MINOR,
        ItemID.SCROLL_CASE_BEGINNER_MAJOR, 50, 100, 12, ItemID.WOODPLANK),
    EASY("Easy", 0x83c583, ItemID.TRAIL_CLUE_EASY_VAGUE001, ItemID.LEAGUE_CLUE_BOX_EASY, ItemID.TRAIL_REWARD_CASKET_EASY,
        VarbitID.SCROLL_CASE_EASY_MINOR, VarbitID.SCROLL_CASE_EASY_MAJOR, ItemID.SCROLL_CASE_EASY_MINOR,
        ItemID.SCROLL_CASE_EASY_MAJOR, 100, 200, 27, ItemID.WOODPLANK),
    MEDIUM("Medium", 0x80b5ed, ItemID.TRAIL_CLUE_MEDIUM_SEXTANT001, ItemID.LEAGUE_CLUE_BOX_MEDIUM, ItemID.TRAIL_REWARD_CASKET_MEDIUM,
        VarbitID.SCROLL_CASE_MEDIUM_MINOR, VarbitID.SCROLL_CASE_MEDIUM_MAJOR, ItemID.SCROLL_CASE_MEDIUM_MINOR,
        ItemID.SCROLL_CASE_MEDIUM_MAJOR, 100, 250, 42, ItemID.PLANK_OAK),
    HARD("Hard", 0xc597ed, ItemID.TRAIL_CLUE_HARD_RIDDLE001, ItemID.LEAGUE_CLUE_BOX_HARD, ItemID.TRAIL_REWARD_CASKET_HARD,
        VarbitID.SCROLL_CASE_HARD_MINOR, VarbitID.SCROLL_CASE_HARD_MAJOR, ItemID.SCROLL_CASE_HARD_MINOR,
        ItemID.SCROLL_CASE_HARD_MAJOR, 50, 150, 55, ItemID.PLANK_TEAK),
    ELITE("Elite", 0xe7c15c, ItemID.TRAIL_CLUE_ELITE_MUSIC001, ItemID.LEAGUE_CLUE_BOX_ELITE, ItemID.TRAIL_REWARD_CASKET_ELITE,
        VarbitID.SCROLL_CASE_ELITE_MINOR, VarbitID.SCROLL_CASE_ELITE_MAJOR, ItemID.SCROLL_CASE_ELITE_MINOR,
        ItemID.SCROLL_CASE_ELITE_MAJOR, 50, 150, 77, ItemID.PLANK_MAHOGANY),
    MASTER("Master", 0xd47a87, ItemID.TRAIL_CLUE_MASTER, ItemID.LEAGUE_CLUE_BOX_MASTER, ItemID.TRAIL_REWARD_CASKET_MASTER,
        VarbitID.SCROLL_CASE_MASTER_MINOR, VarbitID.SCROLL_CASE_MASTER_MAJOR, ItemID.SCROLL_CASE_MASTER_MINOR,
        ItemID.SCROLL_CASE_MASTER_MAJOR, 25, 75, 88, ItemID.PLANK_MAHOGANY);

    static final Tier[] ALL = values();
    static final Tier[] HAND_INS = { EASY, MEDIUM, HARD, ELITE };
    final String name;
    final Color color;
    final int scroll, box, casket, minorBit, majorBit, minorCase, majorCase, minorAt, majorAt, level, plank;

    Tier(String name, int rgb, int scroll, int box, int casket, int minorBit, int majorBit, int minorCase,
         int majorCase, int minorAt, int majorAt, int level, int plank)
    {
        this.name = name;
        this.color = new Color(rgb);
        this.scroll = scroll;
        this.box = box;
        this.casket = casket;
        this.minorBit = minorBit;
        this.majorBit = majorBit;
        this.minorCase = minorCase;
        this.majorCase = majorCase;
        this.minorAt = minorAt;
        this.majorAt = majorAt;
        this.level = level;
        this.plank = plank;
    }

    static int capacity(boolean quest, boolean minor, boolean major, boolean mimic)
    {
        return quest ? 2 + (minor ? 1 : 0) + (major ? 1 : 0) + (mimic ? 1 : 0) : 1;
    }

    @Override
    public String toString()
    {
        return name;
    }
}
