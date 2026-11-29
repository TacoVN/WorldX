package com.worldx.config;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.StructureSet;

public enum WorldXSeedType {
	BURIED_TREASURE("buried_treasure", 5, BuiltinStructureSets.BURIED_TREASURES),
	SHIPWRECK("shipwreck", 5, BuiltinStructureSets.SHIPWRECKS),
	VILLAGE("village", 7, BuiltinStructureSets.VILLAGES),
	RUINED_PORTAL("ruined_portal", 6, BuiltinStructureSets.RUINED_PORTALS),
	DESERT_TEMPLE("desert_temple", 7, BuiltinStructureSets.DESERT_PYRAMIDS),
	PILLAGER_OUTPOST("pillager_outpost", 7, BuiltinStructureSets.PILLAGER_OUTPOSTS),
	TRIAL_CHAMBER("trial_chamber", 6, BuiltinStructureSets.TRIAL_CHAMBERS),
	ABANDONED_CAMP("abandoned_camp", 7, BuiltinStructureSets.ABANDONED_CAMP),
	JUNGLE_TEMPLE("jungle_temple", 7, BuiltinStructureSets.JUNGLE_TEMPLES);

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
		return Component.translatable("worldx.seed_type." + this.id);
	}

	public Component tooltipText() {
		return Component.translatable("worldx.seed_type." + this.id + ".desc");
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
