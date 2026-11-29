package com.worldx;

import com.worldx.config.WorldXConfig;
import net.fabricmc.api.ClientModInitializer;

public final class WorldXClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		WorldXConfig.load();
	}
}
