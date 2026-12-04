package com.wheelislands.world;

/** Shared, lazily seeded holder used by the chunk generator and the biome source of one world. */
public final class LayoutHolder {
	public final IslandLayout.Params params;
	private volatile IslandLayout layout;

	public LayoutHolder(IslandLayout.Params params) {
		this.params = params;
	}

	public IslandLayout get() {
		IslandLayout l = layout;
		if (l == null) {
			synchronized (this) {
				if (layout == null) layout = new IslandLayout(params, 0L);
				l = layout;
			}
		}
		return l;
	}

	public boolean isSeeded() {
		return layout != null;
	}

	public synchronized IslandLayout init(long seed) {
		if (layout == null || layout.seed != seed) layout = new IslandLayout(params, seed);
		return layout;
	}
}
