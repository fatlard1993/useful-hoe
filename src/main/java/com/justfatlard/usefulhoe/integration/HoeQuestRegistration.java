package com.justfatlard.usefulhoe.integration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import justfatlard.village_quests.api.LessonApi;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * A farmer teaching what a hoe does once this mod is installed.
 *
 * <p>Registered with Village Quests when that mod is present. Nearly everything
 * here is invisible from inside the game: that the whole mod is gated behind an
 * enchantment, that the off-hand picks which job a click does, that a hoe can
 * carry Fortune and that it now means something, and what a wide swing costs
 * the tool.
 *
 * <p>Gains a sixth lesson when {@code emerald-tools} is installed, because that
 * mod answers the question the fifth one raises. The emerald hoe is reached by
 * registry id rather than by compiling against it: one item is not worth a
 * second soft dependency.
 *
 * <p>Area sizes and durability costs quoted below are this mod's defaults, from
 * {@code ModConfig}. They are configurable, so the dialogue says "usually".
 *
 * <p>This class must only be touched behind a mod-loaded check. It refers to
 * Village Quests types directly, so loading it without that mod present throws.
 */
public final class HoeQuestRegistration {
	private HoeQuestRegistration() {}

	private static final Identifier REACH = Identifier.fromNamespaceAndPath("useful-hoe", "reach");
	private static final Identifier EMERALD_HOE =
		Identifier.fromNamespaceAndPath("emerald-tools-justfatlard", "emerald_hoe");

	private static final boolean EMERALD_TOOLS = FabricLoader.getInstance().isModLoaded("emerald-tools-justfatlard");

	/** Resolved on every call: registries are not filled when this craft registers. */
	private static Item emeraldHoe() {
		return BuiltInRegistries.ITEM.getOptional(EMERALD_HOE).orElse(null);
	}

	private static boolean isHoe(ItemStack stack) {
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		return id != null && id.getPath().endsWith("_hoe");
	}

	/** Reach I on a book, for the farmer to set down beside your hoe. */
	private static ItemStack reachBook(ServerLevel world) {
		return world.registryAccess()
			.lookup(net.minecraft.core.registries.Registries.ENCHANTMENT)
			.flatMap(registry -> registry.get(ResourceKey.create(net.minecraft.core.registries.Registries.ENCHANTMENT, REACH)))
			.map(enchantment -> {
				ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
				ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
				stored.set(enchantment, 1);
				book.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
				return book;
			})
			.orElse(null);
	}

	private static Predicate<ItemStack> atLeast(Item item, int count) {
		return stack -> stack.is(item) && stack.getCount() >= count;
	}

	public static void register() {
		LessonApi.register(new LessonApi.Craft(
			"useful-hoe:farming",
			"farmer",
			LessonApi.Policy.standard(),
			lessons(),
			new LessonApi.Openings(
				LessonApi.lines(
					"{former} died, I'm afraid. I'll teach you the rest. ",
					"You were learning from {former}, weren't you? I can take over from here. ",
					"You're {former}'s student! I know what they'd taught you, so let's carry on. "),
				LessonApi.lines(
					"I've got another farming lesson for you, whenever you like!",
					"Are you ready for your next lesson? Ask me for work.",
					"There's one more thing I want to teach you about hoes."),
				LessonApi.lines(
					"{former} died. Their hoe's still leaning against the shed.",
					"Did you hear about {former}? They were teaching you, weren't they? I'm so sorry."),
				LessonApi.lines(
					"You're good with a hoe! Somebody taught you well.",
					"You walked around the crops, and not over them. I like that!",
					"{mentor} taught you, didn't they? They're a very good farmer.")),
			new LessonApi.Hooks() {
				/**
				 * The first lesson hands Reach over rather than asking for it.
				 *
				 * <p>It used to want a hoe that already had the enchantment, which is a strange
				 * thing for a first lesson to ask: the whole apprenticeship is about what Reach
				 * does, and the door to it was knowing already. Worse, the enchantment was in no
				 * obtainment tag at all for a long while, so the door did not open for anybody
				 * playing survival. The farmer teaches it by giving it, the way they give the
				 * bone meal at the end.
				 */
				@Override
				public void onLesson(ServerPlayer player, ServerLevel world, int beat, LessonApi.Teacher teacher) {
					if (beat != 1) return;
					ItemStack book = reachBook(world);
					if (book == null) return;
					teacher.give(book);
				}

				@Override
				public boolean takesTheWork() {
					return false;
				}

				@Override
				public void onGraduate(ServerPlayer player, ServerLevel world, LessonApi.Teacher teacher) {
					teacher.give(new ItemStack(Items.BONE_MEAL, 16));
					teacher.says("Here's some bone meal for your own farm. You've learned everything I know!");
					teacher.laterInTheVillage("Somebody's dug the whole field, and it only took them a minute! I think it was {name}'s student.".replace("{name}", teacher.name()), 0);
				}
			}));
	}

	private static List<LessonApi.Lesson> lessons() {
		List<LessonApi.Lesson> lessons = new ArrayList<>(List.of(
			new LessonApi.Lesson(
				"You can dig a whole strip of field with one click, if your hoe's got the Reach enchantment! Show me a hoe, any hoe, and I'll give you a Reach book.",
				"show {name} a hoe",
				"Put the Reach book on your hoe with an anvil!",
				"Here's a Reach book. Put it on your hoe with an anvil. After that, one click digs lots of squares, and not only one.",
				"There are five levels of Reach. The first digs a strip of three. The fifth digs nine across and eighteen long! It only goes on hoes.",
				null, HoeQuestRegistration::isHoe, 6),

			new LessonApi.Lesson(
				"Today I'll teach you about planting. Would you show me 16 bone meal? You can keep it. You'll need it!",
				"show {name} 16 bone meal",
				"What you hold in your other hand decides what the hoe does.",
				"Hold your hoe, and put the bone meal in your other hand. Now one click feeds all the crops around you! Put seeds in that hand instead, and one click plants them.",
				"It does one job for each click. First it digs the ground, then it plants, then it feeds, and then it harvests. So four clicks can do a whole field!",
				Items.BONE_MEAL, atLeast(Items.BONE_MEAL, 16), 6),

			new LessonApi.Lesson(
				"Harvest some wheat with your hoe, and watch the ground behind you! Then come and show me 32 wheat.",
				"show {name} 32 wheat",
				"The hoe plants the seeds again for you!",
				"Did you see it? When you harvest with your hoe, it plants the seeds again behind you. You never have to do it yourself!",
				"And here's a good trick. Put Fortune on your hoe, and you'll get more from every harvest.",
				Items.WHEAT, atLeast(Items.WHEAT, 32), 8),

			new LessonApi.Lesson(
				"Your hoe can pick berries, and it doesn't hurt the bush. Would you pick some and show me 8 sweet berries?",
				"show {name} 8 sweet berries",
				"The hoe picks the berries and leaves the bush.",
				"The hoe picks the berries, and the bush stays where it is. So you can come back for more!",
				"It works on sugar cane, bamboo, cactus and kelp too. The hoe cuts the top off and leaves the bottom, so they always grow back.",
				Items.SWEET_BERRIES, atLeast(Items.SWEET_BERRIES, 8), 8),

			new LessonApi.Lesson(
				"Have you got a hoe that's a bit worn? Show it to me, and I'll tell you why it wears out so fast.",
				"show {name} a hoe that's been used",
				"Every block you dig wears the hoe a little.",
				"Your hoe gets a bit more worn for every block it digs. If one click digs a hundred blocks, that's a lot of wear! So a big field can use up a hoe very quickly.",
				"Sneak when you only want to do one square. That saves your hoe! And use a strong one, with Unbreaking or Mending on it if you can.",
				null, stack -> isHoe(stack) && stack.isDamaged(), 10)));

		if (EMERALD_TOOLS) lessons.add(emeraldLesson());
		return List.copyOf(lessons);
	}

	/**
	 * The answer to the durability lesson, when the mod that provides it is here.
	 *
	 * <p>The claim is checkable: emerald's enchantability is 20 against
	 * netherite's 15 and diamond's 10, and gold's 22 comes with 32 durability.
	 * For a hoe that is the stat that matters, because the whole mod is behind
	 * an enchantment and Reach V is an expensive roll.
	 */
	private static LessonApi.Lesson emeraldLesson() {
		return new LessonApi.Lesson(
			"This is my last lesson! Would you make an emerald hoe and show it to me? You can keep it. I'll tell you why it's my favorite.",
			"show {name} an emerald hoe",
			"Emerald hoes get better enchantments than diamond or netherite.",
			"An emerald hoe lasts longer than a diamond one, but not as long as a netherite one. The best thing about it is the enchanting table. "
				+ "It gets better enchantments than either of them! Gold's even better for that, but gold hoes break so fast.",
			"So if you want a high level of Reach, try an emerald hoe. And now and then, when you dig with it, you'll find an emerald in the ground!",
			null, stack -> {
				Item hoe = emeraldHoe();
				return hoe != null && stack.is(hoe);
			}, 12);
	}
}
