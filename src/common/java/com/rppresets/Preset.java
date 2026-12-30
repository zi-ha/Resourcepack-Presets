package com.rppresets;

import java.util.List;

/**
 * One saved resource pack preset: the ordered list of enabled pack ids,
 * top of the resource pack screen's "selected" list first.
 */
public record Preset(List<String> packs) {
}
