package com.xanfiend.tftoverlay;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/*
 * ============================================================
 *  TRAIT DATA  --  THIS FILE CHANGES EVERY SET
 * ============================================================
 *  Format: {trait name, "N / N / N" breakpoints, short effect}
 *  Verify breakpoints and effects against Riot patch notes.
 * ============================================================
 */
public final class TraitData {

    // Set 19 "Prismatic Tour" — all 50 traits from CommunityDragon latest
    // sets["19"].traits (checked 2027-01-01 KST). Breakpoints come from each
    // trait's `effects` minUnits list with duplicate/placeholder ranges collapsed
    // (e.g. Heartsteel 7-7 + 7-25000 -> single 7; Pentakill 7 twice -> one 7;
    // True Damage's duplicated 3/5 blocks -> 3 / 5; K/DA's prismatic 21 kept).
    // Effects are CDragon's own description text with its @Var@ placeholders
    // resolved from the first effect's variables and <row>/<rules> markup stripped;
    // nothing is hand-translated or invented. Mystical Instrument is a shop-item
    // trait (minUnits 0), so its breakpoint column shows a dash.
    // Ordered: multi-breakpoint traits A-Z, then single-breakpoint (unique) traits A-Z.
    public static final String[][] TRAITS = {
        {"Arcanist", "2 / 4 / 6", "Your team gains Ability Power, Arcanists gain more."},
        {"Beach Pop", "3 / 5 / 7", "Gain placeable instruments that empower adjacent allies. Empowered allies regenerate 2% Health every 3 seconds."},
        {"Bodyguard", "2 / 4 / 6", "While at least one Bodyguard is alive, your team gains 15 Armor and Magic Resist. Bodyguards gain more."},
        {"Choreographer", "2 / 3 / 4 / 5", "Allies who start in the front 2 rows gain Shield. All other allies gain Damage Amp. Choreographers gain double."},
        {"Classical", "2 / 4 / 6", "Classical champions Captivate enemies in unique ways. They gain Damage Amp, increased by 1% every 6 seconds an enemy is Captivated."},
        {"Collab", "3 / 5", "Collab champions become inspired after taking or dealing damage 8 times, gaining Attack Damage and Ability Power."},
        {"Encore", "2 / 4", "When Encore champions fire projectiles with their Abilities, they fire an extra one with reduced effectiveness."},
        {"Frontman", "2 / 4 / 6", "Your team gains 100 Health. Frontmen gain more, which increases after the first time they cast."},
        {"Gu Feng", "2 / 3 / 4", "Gu Feng champions gain stats, scaling with your player level."},
        {"Heartsteel", "1 / 3 / 5 / 7", "Heartsteel members grant your team bonuses. Choose a Bias, empowering their Ability. Choose a 2nd Bias. Heartsteel champions gain an additional 140% of active Heartsteel bonuses."},
        {"Hitmaker", "2 / 4", "Hitmakers gain 12% Attack Damage. The Hitmakers with the most items become Big Shots, gaining even more Attack Damage."},
        {"Hyperpop", "2 / 3 / 4 / 5", "Hyperpop champions gain Health and Attack Speed. After player combat, they generate 3/6/12/40 Hype based on their star level + 1 Hype per takedown."},
        {"Illbeats", "2 / 3 / 4", "Open the Illbeats Mixer to allocate Decibels. Illbeats champions receive different stats based on your mix. Your team gains 50% of the mix."},
        {"Ionic Spark", "3 / 5 / 7 / 10", "Fans cheer on Ionic Spark members with gifts every 4 seconds. Ionic Spark members gain Health."},
        {"Jazz", "2 / 3 / 4", "For each active trait (except uniques), your team gains bonus Health and Damage Amp."},
        {"Juggernaut", "2 / 4 / 6", "Juggernauts gain Durability, increasing based on their missing Health."},
        {"K/DA", "3 / 5 / 7 / 10 / 13 / 15 / 21", "K/DA champions release new songs based on their total star level. At combat start and after 8 seconds, they gain power for each of their songs."},
        {"Manager", "2 / 3 / 4", "Gain a spotlight hex. The ally standing in it gains bonuses at combat start and every 5 seconds."},
        {"Pentakill", "3 / 5 / 7", "Pentakill members gain Attack Damage and Ability Power."},
        {"Prodigy", "2 / 3 / 4 / 5", "Your team gains 1 Mana Regen. Prodigies gain more."},
        {"R&B", "1 / 2", "Your team takes 6% less damage from Abilities. Your strongest Mel and Rell are soul-linked. 70% of damage Mel takes is redirected to Rell. Rell heals for 25% of damage dealt by Mel."},
        {"Renegade", "2 / 3 / 4 / 5", "Renegades gain Precision, Critical Strike Chance, and Critical Strike Damage."},
        {"Rock", "3 / 4 / 5 / 7", "Summon the Infernal Idol. He heals for 10% of damage dealt by Rock champions. On cast, he fires a massive blast through the most enemies! Every 3 seconds he lives, 2 bolts blast nearby enemies, repeating 18% of damage dealt by Rock champions as magic damage."},
        {"Slayer", "2 / 4 / 6", "Slayers gain Attack Speed and Omnivamp, which increases up to 100%, based on their missing Health."},
        {"Swiftstriker", "2 / 3 / 4 / 5", "Your team gains 10% Attack Speed."},
        {"Trickshot", "2 / 3 / 4", "Trickshots' attacks and Abilities ricochet. Each ricochet deals a percentage of the previous bounce's damage."},
        {"True Damage", "3 / 5", "While on the A-Side, earn Bling for winning player combat. On the B-Side, earn Bling for losing."},
        {"8-Bit", "1", "Keep score of your team's damage dealt, with Miss Fortune's damage contributing triple. When you beat a high score, get a prize."},
        {"Beat Master", "1", "At 50% Health, Rell mounts up and fully heals over 1.5 seconds."},
        {"Boy Band", "1", "Rakan is accompanied by 2 placeable clones that have 50% of his max Health, deal 30% damage, and copy his completed, Radiant, and Emblem items."},
        {"Composer", "1", "Mystical Instruments can appear in your Shop. There is one of each rarity."},
        {"Country", "1", "Combat start: If your strongest Alistar has over 450 bonus Health, he gains 15% Durability."},
        {"Disco", "1", "Your team heals for 0.8% max Health per second."},
        {"EDM", "2", "EDM Abilities become harder, better, faster, and stronger."},
        {"Emo", "1", "Amumu gains 25/40/55 Armor and Magic Resist if he starts combat with no adjacent allies."},
        {"Freestyle", "1", "Akali gains a different passive on each side of the True Damage record. A-Side prints gold. B-Side restores player health."},
        {"Goth", "1", "The first time your strongest Zeri damages an enemy each combat, vampiric bats steal 8% Attack Damage from them, bringing it back to her."},
        {"Hype Man", "1", "Whenever a Hyperpop champion deals 2500 damage or takes 2500 damage, store an extra Hyperpop Hype."},
        {"Indie", "1", "After combat, Seraphine attracts new followers, granting you a random champion. When you 3-star a champion, she becomes a Rising Star, upgrading her Ability and granting you a special subscriber reward."},
        {"Mariachi", "1", "When Nidalee casts her Ability while above 75% Health, she transforms into Cougar Form and casts Pounce Party. Otherwise, she casts Dance of Life."},
        {"Melodic Heart", "1", "For the first 12 seconds of combat, your strongest Gwen is surrounded by Mist and cannot be targeted by attacks. Allies gain 10% Durability while within the Mist."},
        {"Mystical Instrument", "—", "Collect all five Mystical instruments to write Malzahar's masterpiece and unlock Baron Nashor!"},
        {"One Monster Band", "1", "Baron Nashor takes up 2 team slots and is unstoppable."},
        {"Producer", "1", "When Sona is fielded, choose a band to feature, gaining their trait."},
        {"Record Mogul", "1", "Gain a Record Contract now and every 4 rounds. Contracted champions gain 5% Damage Amp and their kills grant Dr. Mundo 25 permanent Health."},
        {"Rising Star", "1", "After combat, Seraphine attracts new followers, granting you a random champion. When you 3-star a champion, she becomes a Rising Star, upgrading her Ability and granting you a special subscriber reward."},
        {"Superstar", "1", "After combat, Seraphine attracts new followers, granting you a random champion. When you 3-star a champion, she becomes a Rising Star, upgrading her Ability and granting you a special subscriber reward."},
        {"Synthwave", "1", "At 35% Health, gain Shield for 4 seconds equal to 40% of Healing and Shielding received this combat."},
        {"Tango", "1", "Twisted Fate marks the nearest ally as his Tango Partner. They ignite with passion, gaining 15% Attack Speed. Their damage 1% Burns and 33% Wounds enemies for 3 seconds."},
        {"Windblessed", "1", "Combat Start: Your strongest Janna releases a tornado that travels forward, knocking up enemies in its path for 1.25/1.75/99 seconds."},
    };

    // Korean trait names, keyed by the English trait name in TRAITS above.
    // Verified against live CommunityDragon ko_kr.json Set 19: each English
    // trait matched to its CDragon trait by apiName (DA_Arcanist19 -> 비전 마법사,
    // DA_DemonVision19 -> 락, DA_GlitterBomb19 -> 하이퍼팝 ...). No entry is
    // translated by hand. ScreenScanner matches Korean OCR text against these
    // aliases and reports the canonical English trait name (also used by the
    // Akali variant trait-context disambiguation).
    public static final Map<String, String> KO_NAMES;
    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("Arcanist", "비전 마법사");
        m.put("Beach Pop", "비치 팝");
        m.put("Bodyguard", "경호대");
        m.put("Choreographer", "안무가");
        m.put("Classical", "클래식");
        m.put("Collab", "콜라보");
        m.put("Encore", "앙코르");
        m.put("Frontman", "프론트맨");
        m.put("Gu Feng", "고풍");
        m.put("Heartsteel", "HEARTSTEEL");
        m.put("Hitmaker", "스타 제조기");
        m.put("Hyperpop", "하이퍼팝");
        m.put("Illbeats", "일류 비트");
        m.put("Ionic Spark", "Ionic Spark");
        m.put("Jazz", "재즈");
        m.put("Juggernaut", "전쟁기계");
        m.put("K/DA", "K/DA");
        m.put("Manager", "매니저");
        m.put("Pentakill", "펜타킬");
        m.put("Prodigy", "신동");
        m.put("R&B", "R&B");
        m.put("Renegade", "무법자");
        m.put("Rock", "락");
        m.put("Slayer", "학살자");
        m.put("Swiftstriker", "신속타격대");
        m.put("Trickshot", "재주꾼");
        m.put("True Damage", "True Damage");
        m.put("8-Bit", "8비트");
        m.put("Beat Master", "비트의 대가");
        m.put("Boy Band", "보이 밴드");
        m.put("Composer", "작곡가");
        m.put("Country", "컨트리");
        m.put("Disco", "디스코");
        m.put("EDM", "EDM");
        m.put("Emo", "이모코어");
        m.put("Freestyle", "프리스타일");
        m.put("Goth", "고스족");
        m.put("Hype Man", "바람잡이");
        m.put("Indie", "인디");
        m.put("Mariachi", "마리아치");
        m.put("Melodic Heart", "선율의 심장");
        m.put("Mystical Instrument", "신비로운 악기");
        m.put("One Monster Band", "원 몬스터 밴드");
        m.put("Producer", "프로듀서");
        m.put("Record Mogul", "음반계 거물");
        m.put("Rising Star", "떠오르는 별");
        m.put("Superstar", "슈퍼스타");
        m.put("Synthwave", "신스웨이브");
        m.put("Tango", "탱고");
        m.put("Windblessed", "바람의 축복");
        KO_NAMES = Collections.unmodifiableMap(m);
    }

    /** Korean alias for an English trait name, or null when none is verified. */
    public static String koName(String englishName){
        return englishName == null ? null : KO_NAMES.get(englishName);
    }

    private TraitData() {}
}
