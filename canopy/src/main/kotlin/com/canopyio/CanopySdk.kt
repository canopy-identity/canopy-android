package com.canopyio

/** Facts about the Canopy SDK itself. */
public object CanopySdk {
    /**
     * The version of this SDK: a plain `MAJOR.MINOR.PATCH`, the same string as the tag it is
     * released under and the version it is published to Maven Central with.
     *
     * The build reads the published version from this line, and the release workflow refuses a tag
     * that differs from it, so it is changed only as part of preparing a release (see
     * `CONTRIBUTING.md`).
     */
    public const val VERSION: String = "0.1.0"
}
