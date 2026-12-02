package com.worldx.config;

import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.StructureSet;

public enum WorldXSeedType {
	BURIED_TREASURE("buried_treasure", "BT", 4, BuiltinStructureSets.BURIED_TREASURES),
	TRIAL_CHAMBER("trial_chamber", "TC", 5, BuiltinStructureSets.TRIAL_CHAMBERS),
	ABANDONED_CAMP("abandoned_camp", "AC", 6, BuiltinStructureSets.ABANDONED_CAMP),
	DESERT_TEMPLE("desert_temple", "DT", 6, BuiltinStructureSets.DESERT_PYRAMIDS),
	JUNGLE_TEMPLE("jungle_temple", "JT", 6, BuiltinStructureSets.JUNGLE_TEMPLES),
	PILLAGER_OUTPOST("pillager_outpost", "PO", 7, BuiltinStructureSets.PILLAGER_OUTPOSTS),
	VILLAGE("village", "V", 6, BuiltinStructureSets.VILLAGES),
	RUINED_PORTAL("ruined_portal", "RP", 5, BuiltinStructureSets.RUINED_PORTALS),
	OCEAN_RUINS("ocean_ruins", "OR", 5, BuiltinStructureSets.OCEAN_RUINS),
	SHIPWRECK("shipwreck", "S", 4, BuiltinStructureSets.SHIPWRECKS);

	private final String id;
	private final String shortCode;
	private final int searchRadiusChunks;
	private final ResourceKey<StructureSet> structureSetKey;

	WorldXSeedType(
		final String id,
		final String shortCode,
		final int searchRadiusChunks,
		final ResourceKey<StructureSet> structureSetKey
	) {
		this.id = id;
		this.shortCode = shortCode;
		this.searchRadiusChunks = searchRadiusChunks;
		this.structureSetKey = structureSetKey;
	}

	public String id() {
		return this.id;
	}

	public String shortCode() {
		return this.shortCode;
	}

	public int searchRadiusChunks() {
		return this.searchRadiusChunks;
	}

	public ResourceKey<StructureSet> structureSetKey() {
		return this.structureSetKey;
	}

	public MutableComponent displayName() {
		return WorldXLang.text("worldx.seed_type." + this.id);
	}

	public static WorldXSeedType byId(final String id) {
		for (WorldXSeedType type : values()) {
			if (type.id.equalsIgnoreCase(id)) {
				return type;
			}
		}
		return null;
	}
}
