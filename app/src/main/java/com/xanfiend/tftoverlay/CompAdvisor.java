package com.xanfiend.tftoverlay;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Mid-game coach. Turns the scanned board + econ state into a recommendation:
 * which line to commit to, the items to build on the carry, and the next
 * tempo/econ move. Reads the verified per-patch carry table in ChampItemData
 * (carry -> comp / items / note / tier), so the comp advice reflects the same
 * meta snapshot the BUILDS tab uses rather than anything invented here.
 *
 * Pure logic, no Android — easy to unit test.
 */
public final class CompAdvisor {

    /** The recommendation for the current board. */
    public static final class Rec {
        public boolean hasBoard = false;     // false = nothing scanned yet
        public String comp = "";             // recommended comp (from the best carry present)
        public String carry = "";            // the carry it is built around
        public String[] items = new String[0];
        public String note = "";             // verified one-line plan for that carry/comp
        public String tier = "";             // carry tier S/A/B/C
        public final List<String> alsoCarries = new ArrayList<>(); // other itemizable carries you have
    }

    private static int tierRank(String t){
        if(t==null) return 0;
        switch(t){ case "S": return 4; case "A": return 3; case "B": return 2; case "C": return 1; default: return 0; }
    }

    /** board = champion names currently on your board (stars already stripped). */
    public static Rec recommend(List<String> board){
        Rec r = new Rec();
        if(board == null || board.isEmpty()) return r;
        r.hasBoard = true;
        String bestCarry = null; int bestRank = -1;
        for(String name : new LinkedHashSet<>(board)){
            if(!ChampItemData.has(name)) continue;       // only marked meta carries
            r.alsoCarries.add(name);
            int rk = tierRank(ChampItemData.tierOf(name));
            if(rk > bestRank){ bestRank = rk; bestCarry = name; }
        }
        if(bestCarry != null){
            ChampItemData.Build b = ChampItemData.get(bestCarry);
            r.carry = bestCarry; r.comp = b.comp; r.items = b.items; r.note = b.note;
            r.tier = ChampItemData.tierOf(bestCarry);
            r.alsoCarries.remove(bestCarry);
        }
        return r;
    }

    /** First number of a "3-2" stage string, or 0 if unknown. */
    public static int stageOf(String stageRound){
        if(stageRound == null) return 0;
        int dash = stageRound.indexOf('-');
        String s = dash > 0 ? stageRound.substring(0, dash) : stageRound;
        try { return Integer.parseInt(s.trim()); } catch(Exception e){ return 0; }
    }

    /** Second number of a "3-2" stage string, or 0 if unknown. */
    public static int roundOf(String stageRound){
        if(stageRound == null) return 0;
        int dash = stageRound.indexOf('-');
        if(dash < 0 || dash + 1 >= stageRound.length()) return 0;
        try { return Integer.parseInt(stageRound.substring(dash + 1).trim()); }
        catch(Exception e){ return 0; }
    }

    /** Roughly the level a standard player holds at this stage-round (greedy-but-safe
     *  benchmarks: L4 @2-1, L5 @2-5, L6 @3-2, L7 @4-1, L8 @4-5, L9 @5-5). 0 if unknown. */
    public static int expectedLevel(String stageRound){
        int stage = stageOf(stageRound), round = roundOf(stageRound);
        if(stage <= 0) return 0;
        if(stage == 1) return 3;
        if(stage == 2) return round >= 5 ? 5 : 4;
        if(stage == 3) return round >= 2 ? 6 : 5;
        if(stage == 4) return round >= 5 ? 8 : 7;
        if(stage == 5) return round >= 5 ? 9 : 8;
        return 9; // stage 6+
    }

    /** "Are you on curve?" — your level vs the stage benchmark. "" if stage unknown. */
    public static String levelCurve(int level, String stageRound){
        int exp = expectedLevel(stageRound);
        if(exp <= 0 || level <= 0) return "";
        int d = level - exp;
        if(d >= 1)  return Loc.t("Ahead of curve (L" + level + " vs ~L" + exp + " standard) — press your HP lead; bank or push for 5-costs.",
                "곡선보다 앞섬 (L" + level + " vs 표준 ~L" + exp + ") — 체력 우위를 활용해 골드를 모으거나 5코스트를 노리세요.");
        if(d == 0)  return Loc.t("On curve (L" + level + ") — standard tempo for " + stageRound + ".",
                "곡선에 맞음 (L" + level + ") — " + stageRound + " 표준 템포입니다.");
        if(d == -1) return Loc.t("Slightly behind (L" + level + " vs ~L" + exp + ") — get back on level unless you're slow-rolling on purpose.",
                "약간 뒤처짐 (L" + level + " vs ~L" + exp + ") — 의도적 슬로우 롤이 아니라면 레벨을 맞추세요.");
        return Loc.t("Behind curve (L" + level + " vs ~L" + exp + ") — stabilize HP first, then catch levels.",
                "곡선보다 뒤처짐 (L" + level + " vs ~L" + exp + ") — 먼저 체력을 안정화한 뒤 레벨을 따라가세요.");
    }

    /** Standard tempo guidance from gold / level / stage. Meta-agnostic — the
     *  comp-specific roll plan comes from the carry note shown alongside this. */
    public static String econCall(int level, int gold, String stageRound){
        int stage = stageOf(stageRound);
        StringBuilder s = new StringBuilder();
        // econ band
        if(gold >= 50)      s.append(Loc.t("50+ gold = max interest: you can roll down to 50 freely.  ", "골드 50+ = 최대 이자: 50g까지 자유롭게 리롤할 수 있습니다.  "));
        else if(gold >= 30) s.append(Loc.t("Bank toward 50 for max interest unless you must stabilize.  ", "안정화가 급하지 않으면 최대 이자를 위해 50g까지 모으세요.  "));
        else if(gold >= 20) s.append(Loc.t("Hold interest where you can.  ", "가능하면 이자 구간을 유지하세요.  "));
        // stage/level tempo
        if(stage <= 2)       s.append(Loc.t("Stage 2: build econ, play your strongest board, don't roll.", "2스테이지: 경제를 키우고, 가장 강한 보드로 싸우며 리롤하지 마세요."));
        else if(stage == 3)  s.append(Loc.t("Stage 3: aim level 6 by 3-2; only roll if you're weak or low HP.", "3스테이지: 3-2까지 레벨 6을 목표로, 약하거나 체력이 낮을 때만 리롤하세요."));
        else if(stage == 4)  s.append(Loc.t("Stage 4: the commit spot. Reroll lines slow-roll now; fast-8 lines level to 8 then roll.", "4스테이지: 덱을 확정하는 구간. 리롤 덱은 슬로우 롤, 빠른 8레벨 덱은 8을 찍고 리롤하세요."));
        else if(stage >= 5)  s.append(Loc.t("Stage 5+: complete your final board and push levels for 5-costs.", "5스테이지+: 최종 보드를 완성하고 5코스트를 위해 레벨을 올리세요."));
        else if(level <= 6)  s.append(Loc.t("Level on curve; don't roll your econ away early.", "템포에 맞게 레벨을 올리고, 초반에 경제를 리롤로 날리지 마세요."));
        else                 s.append(Loc.t("Play to your board strength and HP.", "보드 강도와 체력에 맞게 운영하세요."));
        return s.toString();
    }

    private CompAdvisor(){}
}
