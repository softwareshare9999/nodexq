package com.tyl.xiangqi.ndxq;

import com.tyl.xiangqi.ndxq.engine.PikafishEngine;

/** V20.2 的 22 档内置难度配置。数组下标仍从 0 开始，对外编号为下标 + 1。 */
final class DifficultyProfiles {
    private DifficultyProfiles() {}

    static DifficultyProfile[] createDefault() {
        return new DifficultyProfile[] {
                DifficultyProfile.depth(I18n.t(R.string.difficulty_name_1), "HCE", 5, 2, 1),
                DifficultyProfile.nodes(I18n.t(R.string.difficulty_name_2), "HCE", 5, 2, 400),
                DifficultyProfile.nodes(null, "HCE", 5, 2, 700),
                DifficultyProfile.nodes(I18n.t(R.string.difficulty_name_3), "HCE", 5, 2, 1200),
                DifficultyProfile.nodes(null, "HCE", 5, 2, 1900),
                DifficultyProfile.nodes(I18n.t(R.string.difficulty_name_4), "HCE", 5, 2, 2400),
                DifficultyProfile.nodes(null, "HCE", 5, 2, 3200),
                DifficultyProfile.nodes(I18n.t(R.string.difficulty_name_5), "duf", 5, 2, 1000),
                DifficultyProfile.nodes(null, "HCE", 5, 2, 4000),
                DifficultyProfile.nodes(I18n.t(R.string.difficulty_name_6), "duf", 5, 2, 1600),
                DifficultyProfile.nodes(null, "duf", 5, 2, 2100),
                DifficultyProfile.nodes(I18n.t(R.string.difficulty_name_7), "duf", 5, 2, 2800),
                DifficultyProfile.nodes(null, "duf", 5, 2, 3200),
                DifficultyProfile.nodes(null, "duf", 5, 2, 4000),
                DifficultyProfile.nodes(I18n.t(R.string.difficulty_name_8), "duf", 8, 2, 6000),
                DifficultyProfile.nodes(null, "duf", 8, 2, 10000),
                DifficultyProfile.nodes(I18n.t(R.string.difficulty_name_9), "duf", 8, 2, 15000),
                DifficultyProfile.nodes(null, "duf", 8, 2, 25000),
                DifficultyProfile.nodes(I18n.t(R.string.difficulty_name_10), "duf", 10, 2, 40000),
                DifficultyProfile.nodes(I18n.t(R.string.difficulty_name_11), "duf", 10, 2, 120000),
                DifficultyProfile.nodes(I18n.t(R.string.difficulty_name_12), "duf", 5, 2, 1600000),
                DifficultyProfile.nodes(I18n.t(R.string.difficulty_name_13), "925", 3, 4, 4500000)
        };
    }
}

final class DifficultyProfile {
    final String name;
    final String engineSlot;
    final int outBookRounds;
    final int threads;
    final PikafishEngine.SearchLimit limit;

    private DifficultyProfile(String name, String engineSlot, int outBookRounds,
                              int threads, PikafishEngine.SearchLimit limit) {
        this.name = name;
        this.engineSlot = engineSlot;
        this.outBookRounds = outBookRounds;
        this.threads = threads;
        this.limit = limit;
    }

    static DifficultyProfile depth(String name, String slot, int rounds, int threads, int depth) {
        return new DifficultyProfile(name, slot, rounds, threads,
                PikafishEngine.SearchLimit.depth(depth));
    }

    static DifficultyProfile nodes(String name, String slot, int rounds, int threads, int nodes) {
        return new DifficultyProfile(name, slot, rounds, threads,
                PikafishEngine.SearchLimit.nodes(nodes));
    }
}
