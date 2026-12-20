package dev.suleyman.cgrknshdskins.cosmetic;

import dev.suleyman.cgrknshdskins.config.ConfigManager;
import net.minecraft.core.ClientAsset;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Extensible registry for future Capes & extra cosmetics (Phase 2+).
 * Already wired into PlayerSkin resolution so adding Capes requires zero changes to the HD skin subsystem.
 */
public final class CosmeticRegistry {
	private static final CosmeticRegistry INSTANCE = new CosmeticRegistry();

	private final Map<String, CosmeticDefinition> registeredCosmetics = new LinkedHashMap<>();

	private CosmeticRegistry() {
	}

	public static CosmeticRegistry getInstance() {
		return INSTANCE;
	}

	public void register(CosmeticDefinition definition) {
		if (definition != null && definition.id() != null && !definition.id().isBlank()) {
			this.registeredCosmetics.put(definition.id(), definition);
		}
	}

	public void unregister(String id) {
		if (id != null) {
			this.registeredCosmetics.remove(id);
		}
	}

	public Optional<CosmeticDefinition> get(String id) {
		if (id == null || id.isBlank()) {
			return Optional.empty();
		}
		return Optional.ofNullable(this.registeredCosmetics.get(id));
	}

	public List<CosmeticDefinition> getByType(CosmeticType type) {
		return this.registeredCosmetics.values().stream()
				.filter(item -> item.type() == type)
				.toList();
	}

	public Collection<CosmeticDefinition> getAll() {
		return Collections.unmodifiableCollection(this.registeredCosmetics.values());
	}

	public Optional<ClientAsset.Texture> resolveActiveCapeTexture() {
		String activeCapeId = ConfigManager.getInstance().getConfig().getSelectedCapeId();
		return get(activeCapeId)
				.filter(item -> item.type() == CosmeticType.CAPE)
				.map(CosmeticDefinition::textureAsset);
	}
}
