package com.tyl.xiangqi.ndxq;

import com.tyl.xiangqi.ndxq.core.XiangqiRules;

final class OpeningPositionValidator {
    private OpeningPositionValidator() {}

    static String validatePieces(char[][] board) {
        if (!kingInPalace(board, 'K', 7) || !kingInPalace(board, 'k', 0)) {
            return I18n.t(R.string.vi_tri_tuong_khong_dung);
        }
        for (char piece : "rnbakcpRNBAKCP".toCharArray()) {
            if (XiangqiRules.countPiece(board, piece) > XiangqiRules.maxPieceCount(piece)) {
                return XiangqiRules.pieceName(piece) + I18n.t(R.string.vuot_qua_so_luong_cho_phep);
            }
        }
        return null;
    }

    private static boolean kingInPalace(char[][] board, char king, int firstRow) {
        if (XiangqiRules.countPiece(board, king) != 1) return false;
        for (int row = firstRow; row < firstRow + 3; row++) {
            for (int col = 3; col <= 5; col++) {
                if (board[row][col] == king) return true;
            }
        }
        return false;
    }

    static String validateForPlay(char[][] board, boolean redToMove) {
        String invalid = validatePieces(board);
        if (invalid != null) return invalid;

        boolean[][] homePawns = new boolean[2][9];
        for (int row = 0; row < 10; row++) {
            for (int col = 0; col < 9; col++) {
                char piece = board[row][col];
                boolean red = XiangqiRules.isRed(piece);
                int rank = red ? 9 - row : row;
                if (!reachable(piece, rank, col)) {
                    return XiangqiRules.pieceName(piece) + I18n.t(R.string.vi_tri_khong_hop_le);
                }
                if ((piece == 'P' || piece == 'p') && rank < 5) {
                    boolean[] files = homePawns[red ? 0 : 1];
                    if (files[col]) return I18n.t(R.string.binh_chua_qua_ha_khong_cung_cot);
                    files[col] = true;
                }
            }
        }
        if (XiangqiRules.isInCheck(board, !redToMove)) {
            return I18n.t(R.string.tuong_khong_doi_mat_ben_di_khong_bi_chieu);
        }
        if (XiangqiRules.generateLegalMoves(board, redToMove).isEmpty()) {
            return I18n.t(R.string.ben_di_truoc_khong_co_nuoc_hop_le);
        }
        return null;
    }

    private static boolean reachable(char piece, int rank, int col) {
        switch (Character.toLowerCase(piece)) {
            case 'a':
                return (rank == 1 && col == 4)
                        || ((rank == 0 || rank == 2) && (col == 3 || col == 5));
            case 'b':
                return (rank == 2 && col % 4 == 0)
                        || ((rank == 0 || rank == 4) && (col == 2 || col == 6));
            case 'p':
                return rank >= 5 || (rank >= 3 && col % 2 == 0);
            default:
                return true;
        }
    }
}
