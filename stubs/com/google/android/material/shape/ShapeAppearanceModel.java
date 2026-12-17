package com.google.android.material.shape;

public class ShapeAppearanceModel {
    public static Builder builder() { return new Builder(); }
    public static class Builder {
        public Builder setAllCornerSizes(float cornerSize) { return this; }
        public ShapeAppearanceModel build() { return new ShapeAppearanceModel(); }
    }
}
