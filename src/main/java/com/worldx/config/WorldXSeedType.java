package com.worldx.config;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.StructureSet;

public enum WorldXSeedType {
	BURIED_TREASURE("buried_treasure", 3, BuiltinStructureSets.BURIED_TREASURES),
	SHIPWRECK("shipwreck", 4, BuiltinStructureSets.SHIPWRECKS),
	OCEAN_RUINS("ocean_ruins", 5, BuiltinStructureSets.OCEAN_RUINS),
	VILLAGE("village", 6, BuiltinStructureSets.VILLAGES),
	RUINED_PORTAL("ruined_portal", 5, BuiltinStructureSets.RUINED_PORTALS),
	DESERT_TEMPLE("desert_temple", 6, BuiltinStructureSets.DESERT_PYRAMIDS),
	PILLAGER_OUTPOST("pillager_outpost", 7, BuiltinStructureSets.PILLAGER_OUTPOSTS),
	TRIAL_CHAMBER("trial_chamber", 5, BuiltinStructureSets.TRIAL_CHAMBERS),
	ABANDONED_CAMP("abandoned_camp", 6, BuiltinStructureSets.ABANDONED_CAMP),
	JUNGLE_TEMPLE("jungle_temple", 6, BuiltinStructureSets.JUNGLE_TEMPLES);

	private final String id;
	private final int searchRadiusChunks;
	private final ResourceKey<StructureSet> structureSetKey;

	WorldXSeedType(final String id, final int searchRadiusChunks, final ResourceKey<StructureSet> structureSetKey) {
		this.id = id;
		this.searchRadiusChunks = searchRadiusChunks;
		this.structureSetKey = structureSetKey;
	}

	public String id() {
		return this.id;
	}

	public int searchRadiusChunks() {
		return this.searchRadiusChunks;
	}

	public ResourceKey<StructureSet> structureSetKey() {
		return this.structureSetKey;
	}

	public Component displayName() {
		return WorldXLang.text("worldx.seed_type." + this.id);
	}

	public Component tooltipText() {
		return WorldXLang.text("worldx.seed_type." + this.id + ".desc");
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
