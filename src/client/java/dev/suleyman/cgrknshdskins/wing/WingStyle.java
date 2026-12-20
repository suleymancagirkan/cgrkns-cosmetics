package dev.suleyman.cgrknshdskins.wing;

public enum WingStyle {
	/**
	 * CraftRise-style high-detail pixel-art feathered wing (or custom uploaded PNG)
	 * extruded into true 3D voxels across 3 articulated ripple-flapping joints.
	 */
	PIXEL_FEATHER,

	/**
	 * Classic 3D Dragon / Bat wing ("Kanat Modu" style) with sculpted 3D humerus/forearm bones,
	 * knuckle claw, 3 radiating 3D finger ribs, and curved scalloped dark membranes.
	 */
	SCULPTED_DRAGON,

	/**
	 * Blockbench / Glider style multi-layered 3D voxel wing built from 3D crest armor beams,
	 * overlapping 3D covert plumes, and stepped 3D primary/secondary flight feather blades.
	 */
	SCULPTED_VOXEL
}
