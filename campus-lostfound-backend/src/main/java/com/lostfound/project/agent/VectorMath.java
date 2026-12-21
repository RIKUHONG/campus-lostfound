package com.lostfound.project.agent;

/** BGE large vectors are checked before storage and before similarity computation. */
final class VectorMath {
    static final int DIMENSIONS = 1024;

    private VectorMath() {
    }

    static void validate(double[] vector) {
        if (vector == null || vector.length != DIMENSIONS) {
            throw new IllegalArgumentException("BGE 向量必须为 " + DIMENSIONS + " 维");
        }
        double magnitude = 0;
        for (double value : vector) {
            if (!Double.isFinite(value)) {
                throw new IllegalArgumentException("向量包含非有限数值");
            }
            magnitude = Math.hypot(magnitude, value);
        }
        if (magnitude == 0 || !Double.isFinite(magnitude)) {
            throw new IllegalArgumentException("向量模长必须为有限正数");
        }
    }

    static double cosine(double[] left, double[] right) {
        validate(left);
        validate(right);
        double leftMagnitude = 0;
        double rightMagnitude = 0;
        for (int i = 0; i < DIMENSIONS; i++) {
            leftMagnitude = Math.hypot(leftMagnitude, left[i]);
            rightMagnitude = Math.hypot(rightMagnitude, right[i]);
        }
        double cosine = 0;
        for (int i = 0; i < DIMENSIONS; i++) {
            cosine += (left[i] / leftMagnitude) * (right[i] / rightMagnitude);
        }
        return Math.max(-1, Math.min(1, cosine));
    }
}
