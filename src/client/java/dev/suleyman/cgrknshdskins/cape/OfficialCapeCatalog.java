package dev.suleyman.cgrknshdskins.cape;

import java.nio.file.Path;
import java.util.List;

/**
 * Curated catalog of official Minecraft Java Edition capes (as listed on NameMC / Minecraft Wiki),
 * pointing to Mojang's official CDN (textures.minecraft.net) and cached locally on disk.
 */
public final class OfficialCapeCatalog {
	private static final String CDN = "https://textures.minecraft.net/texture/";

	public record OfficialCapeSpec(String slug, String displayName, String badge, String textureHash) {
		public String id() {
			return CapeEntry.OFFICIAL_PREFIX + this.slug;
		}

		public String url() {
			return CDN + this.textureHash;
		}

		public CapeEntry toEntry(Path cacheDir) {
			return new CapeEntry(
					id(),
					this.displayName,
					this.badge,
					true,
					url(),
					cacheDir.resolve(this.slug + ".png"),
					64,
					32
			);
		}
	}

	public static final List<OfficialCapeSpec> ALL = List.of(
			// Classic MineCon Capes
			new OfficialCapeSpec("minecon_2011", "MineCon 2011", "2011", "953cac8b779fe41383e675ee2b86071a71658f2180f56fbce8aa315ea70e2ed6"),
			new OfficialCapeSpec("minecon_2012", "MineCon 2012", "2012", "a2e8d97ec79100e90a75d369d1b3ba81273c4f82bc1b737e934eed4a854be1b6"),
			new OfficialCapeSpec("minecon_2013", "MineCon 2013", "2013", "153b1a0dfcbae953cdeb6f2c2bf6bf79943239b1372780da44bcbb29273131da"),
			new OfficialCapeSpec("minecon_2015", "MineCon 2015", "2015", "b0cc08840700447322d953a02b965f1d65a13a603bf64b17c803c21446fe1635"),
			new OfficialCapeSpec("minecon_2016", "MineCon 2016", "2016", "e7dfea16dc83c97df01a12fabbd1216359c0cd0ea42f9999b6e97c584963e980"),
			new OfficialCapeSpec("founders", "Founder's Cape", "2019", "99aba02ef05ec6aa4d42db8ee43796d6cd50e4b2954ab29f0caeb85f96bf52a1"),

			// Community & Event Capes
			new OfficialCapeSpec("migrator", "Migrator", "2021", "2340c0e03dd24a11b15a8b33c2a7e9e32abb2051b2481d0ba7defd635ca7a933"),
			new OfficialCapeSpec("vanilla", "Vanilla", "2022", "f9a76537647989f9a0b6d001e320dac591c359e9e61a31f4ce11c88f207f0ad4"),
			new OfficialCapeSpec("cherry_blossom", "Cherry Blossom", "2023", "afd553b39358a24edfe3b8a9a939fa5fa4faa4d9a9c3d6af8eafb377fa05c2bb"),
			new OfficialCapeSpec("15th_anniversary", "15th Anniversary", "2024", "cd9d82ab17fd92022dbd4a86cde4c382a7540e117fae7b9a2853658505a80625"),
			new OfficialCapeSpec("purple_heart", "Purple Heart", "Twitch", "cb40a92e32b57fd732a00fc325e7afb00a7ca74936ad50d8e860152e482cfbde"),
			new OfficialCapeSpec("followers", "Follower's", "TikTok", "569b7f2a1d00d26f30efe3f9ab9ac817b1e6d35f4f3cfb0324ef2d328223d350"),
			new OfficialCapeSpec("mcc_15th", "MCC 15th Year", "MCC", "56c35628fe1c4d59dd52561a3d03bfa4e1a76d397c8b9c476c2f77cb6aebb1df"),
			new OfficialCapeSpec("mc_experience", "MC Experience", "Event", "fe8a02dfe9e390e44ff33d69feef9d3943f76d3901015bbd50f0b67722d288bd"),
			new OfficialCapeSpec("mojang_office", "Mojang Office", "2024", "5c29410057e32abec02d870ecb52ec25fb45ea81e785a7854ae8429d7236ca26"),
			new OfficialCapeSpec("menace", "Menace", "2025", "dbc21e222528e30dc88445314f7be6ff12d3aeebc3c192054fba7e3b3f8c77b1"),
			new OfficialCapeSpec("home", "Home", "2025", "1de21419009db483900da6298a1e6cbf9f1bc1523a0dcdc16263fab150693edd"),
			new OfficialCapeSpec("yearn", "Yearn", "2025", "308b32a9e303155a0b4262f9e5483ad4a22e3412e84fe8385a0bdd73dc41fa89"),
			new OfficialCapeSpec("pan", "Pancape", "Special", "28de4a81688ad18b49e735a273e086c18f1e3966956123ccb574034c06f5d336"),
			new OfficialCapeSpec("common", "Common", "2025", "5ec930cdd2629c8771655c60eebeb867b4b6559b0e6d3bc71c40c96347fa03f0"),
			new OfficialCapeSpec("copper", "Copper", "2025", "5e6f3193e74cd16cdd6637d9bae5484e3a37ff2a14c2d157c659a07810b1bdca"),

			// Mojang Staff, Creator & Rare Capes
			new OfficialCapeSpec("mojang_studios", "Mojang Studios", "Staff", "9e507afc56359978a3eb3e32367042b853cddd0995d17d0da995662913fb00f7"),
			new OfficialCapeSpec("mojang_classic", "Mojang Classic", "Staff", "5786fe99be377dfb6858859f926c4dbc995751e91cee373468c5fbf4865e7151"),
			new OfficialCapeSpec("realms_mapmaker", "Realms Mapmaker", "Creator", "17912790ff164b93196f08ba71d0e62129304776d0f347334f8a6eae509f8a56"),
			new OfficialCapeSpec("mojira_moderator", "Mojira Moderator", "Mod", "ae677f7d98ac70a533713518416df4452fe5700365c09cf45d0d156ea9396551"),
			new OfficialCapeSpec("translator", "Translator", "Lang", "1bf91499701404e21bd46b0191d63239a4ef76ebde88d27e4d430ac211df681e"),
			new OfficialCapeSpec("translator_cn", "Translator (CN)", "Lang", "2262fb1d24912209490586ecae98aca8500df3eff91f2a07da37ee524e7e3cb6"),
			new OfficialCapeSpec("cobalt", "Cobalt", "Rare", "ca35c56efe71ed290385f4ab5346a1826b546a54d519e6a3ff01efa01acce81"),
			new OfficialCapeSpec("scrolls", "Scrolls", "Rare", "3efadf6510961830f9fcc077f19b4daf286d502b5f5aafbd807c7bbffcaca245"),
			new OfficialCapeSpec("prismarine", "Prismarine", "Special", "d8f8d13a1adf9636a16c31d47f3ecc9bb8d8533108aa5ad2a01b13b1a0c55eac"),
			new OfficialCapeSpec("valentine", "Valentine", "Special", "e578ef995fabcf0a94768f9651ac3aaba30c59ef85d2438e9b3e0cc1d810652b"),
			new OfficialCapeSpec("birthday", "Birthday", "Rare", "2056f2eebd759cce93460907186ef44e9192954ae12b227d817eb4b55627a7fc"),
			new OfficialCapeSpec("millionth_customer", "Millionth", "1/1", "70efffaf86fe5bc089608d3cb297d3e276b9eb7a8f9f2fe6659c23a2d8b18edf"),
			new OfficialCapeSpec("turtle", "Turtle", "1/1", "5048ea61566353397247d2b7d946034de926b997d5e66c86483dfb1e031aee95"),
			new OfficialCapeSpec("snowman", "Snowman", "1/1", "23ec737f18bfe4b547c95935fc297dd767bb84ee55bfd855144d279ac9bfd9fe"),
			new OfficialCapeSpec("spade", "Spade", "1/1", "2e002d5e1758e79ba51d08d92a0f3a95119f2f435ae7704916507b6c565a7da8")
	);

	private OfficialCapeCatalog() {
	}
}
