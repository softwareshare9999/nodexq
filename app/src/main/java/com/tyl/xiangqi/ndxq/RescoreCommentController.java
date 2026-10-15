package com.tyl.xiangqi.ndxq;

import com.tyl.xiangqi.ndxq.core.PositionScore;
import java.util.List;

/** Writes the optional re-score summary line without changing the user's comment body. */
final class RescoreCommentController {
    /** 旧版本写入棋谱注释的前缀；切换语言后仍需识别并替换。 */
    private static final String LEGACY_PREFIX = "【节点象棋重新打分：";

    private final MainActivity host;

    RescoreCommentController(MainActivity host) {
        this.host = host;
    }

    void updateInitialComment() {
        if (!host.initialScoreKnown || !host.initialRescoreScoreKnown) return;
        host.initialComment = withSummary(host.initialComment,
                summary(host.initialScoreRed, host.initialMatePly));
    }

    void updateMainComment(int index) {
        if (index < 0 || index >= host.moveComments.size()
                || index >= host.redPerspectiveScores.size()
                || index >= host.scoreMatePlies.size()
                || index >= host.scoreKnown.size()
                || index >= host.rescoreScoreKnown.size()
                || !Boolean.TRUE.equals(host.scoreKnown.get(index))
                || !Boolean.TRUE.equals(host.rescoreScoreKnown.get(index))) return;
        host.moveComments.set(index, withSummary(host.moveComments.get(index),
                summary(host.redPerspectiveScores.get(index), host.scoreMatePlies.get(index))));
    }

    void updateVariationComment(ManualVariation variation, int index) {
        if (variation == null || index < 0 || index >= variation.comments.size()
                || index >= variation.scores.size() || index >= variation.matePlies.size()
                || index >= variation.scoreKnown.size() || index >= variation.rescoreScoreKnown.size()
                || !Boolean.TRUE.equals(variation.scoreKnown.get(index))
                || !Boolean.TRUE.equals(variation.rescoreScoreKnown.get(index))) return;
        variation.comments.set(index, withSummary(variation.comments.get(index),
                summary(variation.scores.get(index), variation.matePlies.get(index))));
    }

    private String summary(int redScore, int matePly) {
        String prefix = I18n.t(R.string.rescore_comment_prefix);
        String winner = I18n.t(redScore >= 0 ? R.string.rescore_red_win : R.string.rescore_black_win);
        if (matePly == PositionScore.TERMINAL) return prefix + winner + "】";
        if (matePly > 0) return prefix + winner + " M" + matePly + "】";
        if (redScore > 0) return prefix + I18n.t(R.string.rescore_red_advantage) + redScore + "】";
        if (redScore < 0) return prefix + I18n.t(R.string.rescore_black_advantage) + Math.abs(redScore) + "】";
        return prefix + I18n.t(R.string.rescore_even) + "】";
    }

    private String withSummary(String comment, String summary) {
        String body = comment == null ? "" : comment.trim();
        if (body.startsWith(I18n.t(R.string.rescore_comment_prefix)) || body.startsWith(LEGACY_PREFIX)) {
            int lineEnd = body.indexOf('\n');
            body = lineEnd < 0 ? "" : body.substring(lineEnd + 1).trim();
        }
        return body.length() == 0 ? summary : summary + "\n" + body;
    }
}
