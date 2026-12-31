package com.xanfiend.tftoverlay;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Positioning coach. Turns the scanned board into a placement plan: which units
 * go front vs back, which corner the carry hides in, and the evergreen
 * fundamentals that win otherwise-unwinnable rounds.
 *
 * Deliberately meta-agnostic. It reads only slow-changing positioning roles
 * (ThreatData) and the same carry pick the COACH tab uses (ChampItemData tier),
 * so nothing here goes stale with item patches. The base plan is fundamentals +
 * own-board sorting.
 *
 * Pure logic, no Android — easy to unit test.
 */
public final class PositionAdvisor {

    public static final class Plan {
        public boolean hasBoard = false;
        public boolean rolesKnown = true;      // false = ThreatData has no verified roles yet (Set 19)
        public String carry = "";              // main carry to protect (may be "")
        public String carryCorner = "";        // human-readable corner for the carry
        public final List<String> backline  = new ArrayList<>(); // back two rows
        public final List<String> frontline = new ArrayList<>(); // front two rows
        public final List<String> flankers  = new ArrayList<>(); // side/front corner
        public final List<String> tips = new ArrayList<>();      // evergreen checklist
    }

    /** board = champion names on your board (stars stripped). stageRound = "3-2" etc (may be ""). */
    public static Plan plan(List<String> board, String stageRound){
        Plan p = new Plan();
        if(board == null || board.isEmpty()) return p;
        p.hasBoard = true;

        // sort unique units by positioning role — only when verified roles exist.
        // With no role table (e.g. fresh Set 19) every champion would fall back to
        // BACK and the "placement map" would be wrong advice, so leave the lists
        // empty and let the UI say roles are not loaded yet.
        p.rolesKnown = ThreatData.hasVerifiedRoles();
        if(p.rolesKnown){
            for(String name : new LinkedHashSet<>(board)){
                String role = ThreatData.roleOf(name);
                if(ThreatData.FRONT.equals(role))      p.frontline.add(name);
                else if(ThreatData.FLANK.equals(role)) p.flankers.add(name);
                else                                   p.backline.add(name);
            }
        }

        // carry = same pick the COACH tab makes (highest-tier marked carry present)
        CompAdvisor.Rec rec = CompAdvisor.recommend(board);
        p.carry = rec.carry;

        // alternate the carry corner round to round so a scouting opponent can't
        // pre-aim their assassin at the same corner every fight. Even round -> left.
        int round = roundOf(stageRound);
        boolean left = (round % 2) == 0;
        p.carryCorner = left ? Loc.t("BACK-LEFT corner", "후열 왼쪽 구석") : Loc.t("BACK-RIGHT corner", "후열 오른쪽 구석");

        // ---- evergreen fundamentals ----
        if(!p.carry.isEmpty())
            p.tips.add(Loc.t("Put " + p.carry + " in the " + p.carryCorner + ", on the very back row, hugging the wall — max distance from melee threats.",
                    p.carry + "는 " + p.carryCorner + ", 맨 뒷줄 벽 쪽에 두세요 — 근접 위협과 거리를 최대로."));
        else
            p.tips.add(Loc.t("Put your main damage dealer in a back corner on the very back row — max distance from melee threats.",
                    "메인 딜러를 맨 뒷줄 구석에 두세요 — 근접 위협과 거리를 최대로."));
        p.tips.add(Loc.t("Switch the carry corner every round (scout first): a fixed corner lets the enemy pre-aim assassins and blitz hooks at it.",
                "캐리 구석을 라운드마다 바꾸세요 (먼저 정찰): 고정 구석은 적 암살자·블리츠 후크의 표적이 됩니다."));
        if(!p.flankers.isEmpty())
            p.tips.add(Loc.t("Flankers (" + join(p.flankers) + ") go on the opposite side / front corner so they reach the enemy backline, not your own front.",
                    "측면 유닛 (" + join(p.flankers) + ")은 반대편/앞 구석에 두어 아군 전열이 아닌 적 후열에 닿게 하세요."));
        p.tips.add(Loc.t("Spread 1 hex apart against AoE/Blitz boards; clump tight only when YOU have the AoE and they don't.",
                "광역기/블리츠 상대는 1칸 간격으로 흩어지고, 상대에게 광역기가 없고 내 쪽에 있을 때만 뭉치세요."));
        p.tips.add(Loc.t("Drop your tankiest unit next to the carry corner as a body-block so divers eat the tank first.",
                "가장 단단한 유닛을 캐리 구석 옆에 두어 돌격형이 탱커를 먼저 치게 하세요."));
        p.tips.add(Loc.t("Scout the lobby before the round: position to beat the board you're about to fight, then hit READY.",
                "라운드 전에 로비를 정찰해 다음 상대 보드를 이길 배치를 하고 준비를 누르세요."));

        return p;
    }

    private static int roundOf(String stageRound){
        if(stageRound == null) return 0;
        int dash = stageRound.indexOf('-');
        if(dash < 0 || dash+1 >= stageRound.length()) return 0;
        try { return Integer.parseInt(stageRound.substring(dash+1).trim()); }
        catch(Exception e){ return 0; }
    }

    private static String join(List<String> xs){
        StringBuilder b = new StringBuilder();
        for(int i=0;i<xs.size();i++){ if(i>0) b.append(", "); b.append(xs.get(i)); }
        return b.toString();
    }

    private PositionAdvisor(){}
}
