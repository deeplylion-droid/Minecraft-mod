# Minecraft 26.3 + Fabric: API e schemi veri delle mod

Le mod 26.3 del repository sono `mods/chiappe-colossali/` (la più piccola: è il modello da copiare), `mods/disabilities/` e `mods/filo-rosso/`. Gli esempi sono copiati da lì (sotto ogni blocco c'è il file, dalla radice del repository; `// ...` = righe tolte) o controllati nei sorgenti decompilati di 26.3. Se un nome non torna, cercalo con `grep -rn` nei sorgenti di Minecraft (jar `-sources` di Loom scompattato nella scratchpad) o con `javap -cp <jar> <classe>` sui jar di Fabric API in `~/.gradle/caches/modules-2/files-2.1/net.fabricmc.fabric-api/`.

## Indice
1. Toolchain e file del progetto
2. Nomi nuovi
3. Tasti e mouse (SDL3)
4. Registrare: item, suoni, entità, danni, gamerule
5. Dati: attachment e SavedData
6. Pacchetti
7. Disegnare entità: render state, modelli, layer, pose
8. Nel mondo, HUD, schermate
9. Particelle, post effect, risorse
10. Comandi ed eventi
11. Camera, culling, inventario e altri mixin
12. Trappole
12b. Dimensioni, oggetti da indossare, descrizioni
12c. Simple Voice Chat, mondo con strutture pianificate, limiti del giocatore
12d. Strutture da mettere con `/place structure`
12e. Particelle grandi, laser, cannocchiale, luna (Minecraft Letale)
12f. Boss, villaggi e cupole (Tsunami Elementali)
12g. Persone che camminano in costruzioni grandi (Prigioni)
12h. Una casa sott'acqua: liquidi, luce, creature dalle braccia lunghe (Ondate)
12i. Vietare le azioni a un giocatore (Vincoli, Elementi)
12j. Un posto finto che si muove, folla mossa dal codice (Ultimo Ascensore)
13. Cose non ancora usate nel repository

## 1. Toolchain e file del progetto
- Minecraft 26.3 **non è offuscato**: niente mappature né remap, dipendenze con `implementation` (non `modImplementation`), nomi di Mojang.
- Loom **1.19.1** (plugin `net.fabricmc.fabric-loom`), Gradle **9.8.1** con il **wrapper dentro la cartella della mod** (copia `gradlew`, `gradlew.bat`, `gradle/wrapper/` da `mods/chiappe-colossali/`). Compila con `cd mods/<x> && ./gradlew build` → `build/libs/<mod_id>-<versione>.jar`. La CI usa il wrapper della cartella se c'è, con il Java di `java_version`.
- Java **25**, loader **0.19.5**, Fabric API **0.163.0+26.3**. `gradle.properties`: `minecraft_version=26.3`, `loader_version=0.19.5`, `fabric_version=0.163.0+26.3`, `loom_version=1.19.1`, `mod_loader=fabric`, `java_version=25`, poi `mod_id`, `mod_name`, `mod_version`, `maven_group`, `mod_authors`.
- `splitEnvironmentSourceSets()`: codice e mixin client in `src/client/java` e `src/client/resources`, che il server dedicato non vede. Il codice comune non importa classi client: se un item deve fare un effetto sul client usa un hook che il client riempie (`Sided.sonar` in `mods/disabilities/src/main/java/com/disabilities/Sided.java`).

```groovy
plugins {
    // Minecraft 26.x is not obfuscated: no mappings and no remapping, plain `implementation`
    id 'net.fabricmc.fabric-loom' version "${loom_version}"
}
version = project.mod_version
group = project.maven_group
base { archivesName = project.mod_id }
loom {
    // Client code lives in src/client, so the dedicated server never sees it.
    splitEnvironmentSourceSets()
    mods { "${mod_id}" { sourceSet sourceSets.main; sourceSet sourceSets.client } }
}
repositories {}
dependencies {
    minecraft "com.mojang:minecraft:${project.minecraft_version}"
    implementation "net.fabricmc:fabric-loader:${project.loader_version}"
    implementation "net.fabricmc.fabric-api:fabric-api:${project.fabric_version}"
}
processResources {
    def version = project.version
    inputs.property "version", version
    filesMatching("fabric.mod.json") { expand "version": version }
}
// Minecraft 26.3 runs on Java 25
tasks.withType(JavaCompile).configureEach { it.options.release = 25; it.options.encoding = 'UTF-8' }
java { sourceCompatibility = JavaVersion.VERSION_25; targetCompatibility = JavaVersion.VERSION_25 }
```
(da mods/chiappe-colossali/build.gradle, uguale nelle tre mod; compattato su meno righe: copia il file vero. `settings.gradle`: `pluginManagement` con i repository `https://maven.fabricmc.net/`, `mavenCentral()`, `gradlePluginPortal()`, e `rootProject.name`.)

```json
{
  "schemaVersion": 1, "id": "filorosso", "version": "${version}", "name": "Filo Rosso",
  "icon": "assets/filorosso/icon.png", "environment": "*",
  "entrypoints": { "main": ["com.filorosso.FiloRosso"], "client": ["com.filorosso.client.FiloRossoClient"] },
  "mixins": [ "filorosso.mixins.json", { "config": "filorosso.client.mixins.json", "environment": "client" } ],
  "depends": { "fabricloader": ">=0.19.5", "minecraft": "~26.3", "java": ">=25", "fabric-api": "*" }
}
```
(da mods/filo-rosso/src/main/resources/fabric.mod.json, compattato; ci sono anche `description`, `authors`, `contact`, `license`.) Mixin comuni in `src/main/resources/<id>.mixins.json` con `"mixins": [...]`, client in `src/client/resources/<id>.client.mixins.json` con `"client": [...]`; tutti e due con `"required": true`, `"minVersion": "0.8"`, `"package"`, `"compatibilityLevel": "JAVA_25"`, `"injectors": {"defaultRequire": 1}`. Chiappe ha solo quello client. MixinExtras c'è già (`@WrapWithCondition` in `mods/filo-rosso/src/client/java/com/filorosso/client/mixin/MinecraftStartMixin.java`).

Ogni mod ha `public static Identifier id(String path) { return Identifier.fromNamespaceAndPath(MOD_ID, path); }` nella classe principale, e `onInitialize()` chiama `ModSounds.init()`, `ModItems.init()`, `Net.init()`...: metodi vuoti o quasi che caricano la classe e quindi registrano i campi statici (mods/chiappe-colossali/src/main/java/com/chiappe/Chiappe.java).

## 2. Nomi nuovi
| Cosa | 26.3 | Prima (1.21.1, in `mods/below-bedrock`, `mods/jumpscares`) |
|---|---|---|
| Identificatore | `Identifier.fromNamespaceAndPath(ns, p)`, `Identifier.withDefaultNamespace(p)` | `ResourceLocation` |
| Disegno in GUI | `GuiGraphicsExtractor`, metodi `extractRenderState(...)` | `GuiGraphics`, `render(...)` |
| Schermate | `mc.gui.setScreen(s)`, `mc.gui.screen()` | — |
| HUD vanilla | `mc.gui.hud` (classe `Hud`): `setOverlayMessage(c, false)`, `isHidden()` (F1), `toggle()`, `getBossOverlay()`, `getChat()` | per disegnare: `HudRenderCallback` |
| F3 | `mc.debugEntries.isOverlayVisible()` / `setOverlayVisible(false)` | — |
| Render type | `RenderTypes.entityCutout/entityCutoutCull/entityTranslucent/eyes(tex)` (pacchetto `net.minecraft.client.renderer.rendertype`) | `RenderType.eyes(...)` |
| Disegnare | differito: `SubmitNodeCollector.submitModel/submitCustomGeometry/submitNameTag` | `buffers.getBuffer(...)` |
| Nel mondo | `LevelRenderEvents.COLLECT_SUBMITS` | `WorldRenderEvents.AFTER_ENTITIES` |
| Luce | `LightCoordsUtil.FULL_BRIGHT`, `LightCoordsUtil.getLightCoords(level, pos)` | `LightTexture.FULL_BRIGHT`, `LevelRenderer.getLightColor` |
| Ferire | `hurtServer(ServerLevel, DamageSource, float)` | `hurt(DamageSource, float)` |
| Mandare la spinta al client | `syncVelocity = true` | `hurtMarked = true` |
| Action bar dal server | `player.sendOverlayMessage(c)` | `displayClientMessage(c, true)` |
| Lato | `level.isClientSide()` (il campo ora è privato) | `level.isClientSide` (campo) |
| Uso di un item | `InteractionResult use(Level, Player, InteractionHand)` → `InteractionResult.SUCCESS` | `InteractionResultHolder.sidedSuccess(...)` |
| Permessi | `.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))` | `source.hasPermission(2)` |
| Gamerule | `GameRuleBuilder` → `/gamerule <ns>:<nome>`; vanilla `minecraft:advance_time`, `minecraft:spawn_mobs`... | `GameRuleRegistry.register("fadedHauntings", ...)` |
| Pacchetti | `PayloadTypeRegistry.clientboundPlay()` / `serverboundPlay()` | `playS2C()` |
| Tab creative | `CreativeModeTabEvents.modifyOutputEvent(tab)` | `ItemGroupEvents.modifyEntriesEvent` |
| Reload listener | `ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(id, l)` | `ResourceManagerHelper` |
| Entità vanilla | `EntityTypes.LIGHTNING_BOLT` (`EntityType` non ha più le costanti) | — |
| Ricarica tra due colpi | `LivingEntity.damageCooldownTime` | — |
| È giorno | `level.isBrightOutside()` | — |
| Faccia in GUI | `PlayerFaceExtractor.extractRenderState(g, skin, x, y, size, color)` | — |
| Giocatori nel render | entità `Avatar`, `AvatarRenderer<?>`, `AvatarRenderState`, `net.minecraft.client.model.player.PlayerModel` | — |
| Font in un testo | `Style.EMPTY.withFont(new FontDescription.Resource(id))` | — |
| Backend grafici | `com.mojang.renderpearl` (`GlBackend`, `VulkanBackend`), opzione `PreferredGraphicsApi` | — |

## 3. Tasti e mouse (SDL3)
- `InputConstants.KEY_*` sono **scancode SDL3**: A=4 … Z=29 (B=5, G=10, I=12, J=13, O=18, U=24, Y=28, Z=29), `KEY_1`…`KEY_9` = 30…38 ma **`KEY_0` = 39**, Invio=40, Esc=41, Tab=43, Spazio=44, F1=58, F3=60, F5=62. `KeyEvent(key, keycode, modifiers)`: `key()` è lo scancode (confrontalo con `KEY_*`), `keycode()` il keycode (`KEYCODE_A = 97`...). Utili: `event.isEscape()`, `isConfirmation()`, `MIO_TASTO.matches(event)`.
- Mouse: `MOUSE_BUTTON_LEFT = 1`, `MIDDLE = 2`, `RIGHT = 3`. **Mai confrontare con 0**: in Disabilità 1.0.0 le carte non si cliccavano per questo.
- Tasti di vanilla 26.3: **G = `key.quickActions`**, O = `key.friends`, P = `key.socialInteractions`, L progressi, C/X barre salvate, F mano secondaria, Q butta, T chat. Iris usa R/K/O, Simple Voice Chat V/G/M/N/H. Le mod usano Z (Chiappe) e J/Y/U/I/B (Filo Rosso, B è la ruota dei poteri); Disabilità usa G, scelta prima di saperlo.

```java
public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(FiloRosso.id("main"));
public static final KeyMapping MENU = key("menu", InputConstants.KEY_J);
private static KeyMapping key(String name, int key) {
    return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.filorosso." + name, InputConstants.Type.KEYBOARD, key, CATEGORY));
}
// nel tick del client (ClientTickEvents.END_CLIENT_TICK), compattato:
while (MENU.consumeClick()) { /* ... */ mc.gui.setScreen(new CoupleScreen()); }
```
(da mods/filo-rosso/src/client/java/com/filorosso/client/FiloRossoClient.java; nel lang `"key.category.filorosso.main"` e `"key.filorosso.menu"`. Il nome del tasto da mostrare: `MENU.getTranslatedKeyMessage()`.)

## 4. Registrare: item, suoni, entità, danni, gamerule
```java
public static final Item INHALER = register("inhaler", InhalerItem::new, new Item.Properties().durability(16));
private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
    ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Disabilities.id(name));
    return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
}
// in init(): CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> { output.accept(WHITE_CANE); ... });
```
(da mods/disabilities/src/main/java/com/disabilities/item/ModItems.java.)
- `setId(key)` va fatto prima di costruire l'item, altrimenti "Item id not set". Componenti: `.component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)`, `.rarity(Rarity.EPIC)` (mods/filo-rosso/.../item/ModItems.java).
- Nell'item: `public InteractionResult use(Level level, Player player, InteractionHand hand)`, lavoro vero solo se `level instanceof ServerLevel`, poi `stack.hurtAndBreak(1, player, hand)`, `player.getCooldowns().addCooldown(stack, COOLDOWN)`, `return InteractionResult.SUCCESS` (InhalerItem.java).
- Asset: `assets/<ns>/items/<nome>.json` = `{"model": {"type": "minecraft:model", "model": "<ns>:item/<nome>"}}` più `models/item/<nome>.json` (`"parent": "minecraft:item/generated"`, `"textures": {"layer0": "<ns>:item/<nome>"}`). Ricette in `data/<ns>/recipe/` (singolare), ingredienti come stringhe (`"minecraft:gold_block"`), `"result": {"id": "filorosso:broken_heart", "count": 1}`. Loot di un mob: `data/<ns>/loot_table/entities/<nome>.json`.
- Suoni: `Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id))` (mods/chiappe-colossali/src/main/java/com/chiappe/ModSounds.java); `assets/<ns>/sounds.json` con `"fart_atomic": {"subtitle": "subtitles.chiappe.fart_atomic", "sounds": [{"name": "chiappe:fart_atomic1", "attenuation_distance": 24}, ...]}`, file in `assets/<ns>/sounds/*.ogg`. Sul server `level.playSound(null, x, y, z, suono, SoundSource.PLAYERS, volume, pitch)`; nelle schermate `mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F))`. Alcuni `SoundEvents` sono `Holder.Reference`: per `playSound` serve `.value()` (`SoundEvents.GENERIC_EAT.value()`, mods/filo-rosso/.../server/Joining.java).

```java
public static final EntityType<Recisione> RECISIONE = register("recisione",
        EntityType.Builder.<Recisione>of(Recisione::new, MobCategory.MONSTER).sized(2.0F, 9.6F).eyeHeight(9.0F).fireImmune().clientTrackingRange(16));
public static final EntityType<Missile> MISSILE = register("missile",
        EntityType.Builder.<Missile>of(Missile::new, MobCategory.MISC).sized(0.9F, 0.9F).clientTrackingRange(10).updateInterval(2).noSave());
private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
    ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, FiloRosso.id(name));
    return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
}
// in init(): FabricDefaultAttributeRegistry.register(RECISIONE, Recisione.createBossAttributes());
```
(da mods/filo-rosso/src/main/java/com/filorosso/entity/ModEntities.java.)
- Attributi: `Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 400.0).add(Attributes.STEP_HEIGHT, 3.0)` (Recisione.java), `Zombie.createAttributes()...` (Servant.java). Far nascere: `ModEntities.RECISIONE.create(level, EntitySpawnReason.TRIGGERED)`, `setPos(...)`, `level.addFreshEntity(boss)`; un mob normale anche `snapTo(x, y, z, yaw, 0.0F)` e `finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.EVENT, null)` (server/Boss.java, server/Servants.java).
- Firme da sovrascrivere in 26.3 (Recisione, Missile, Grasp): `hurtServer(ServerLevel, DamageSource, float)`, `causeFallDamage(double, float, DamageSource)`, `removeWhenFarAway(double)`, `canUsePortal(boolean)`, `customServerAiStep(ServerLevel)`, `doHurtTarget(ServerLevel, Entity)`, `tickDeath()`, `defineSynchedData(SynchedEntityData.Builder)` con `builder.define(DATA_ACTION, NONE)`, `readAdditionalSaveData(ValueInput)` / `addAdditionalSaveData(ValueOutput)`, `startSeenByPlayer/stopSeenByPlayer(ServerPlayer)` per la barra `ServerBossEvent`. Proiettile: `extends ThrowableProjectile` con `getDefaultGravity()`, `onHit(HitResult)`, `canHitEntity(Entity)`.

Tipi di danno: `data/<ns>/damage_type/fart.json` = `{"exhaustion": 0.1, "message_id": "chiappe.fart", "scaling": "never"}`, più eventuali tag in `data/minecraft/tags/damage_type/` (`bypasses_armor.json` con `"replace": false, "values": [...]`).
```java
public static final ResourceKey<DamageType> FART = ResourceKey.create(Registries.DAMAGE_TYPE, Chiappe.id("fart"));
// ...
DamageSource source = level.damageSources().source(ModDamage.FART, p);
if (!e.hurtServer(level, source, damage * k)) { continue; }
```
(da mods/chiappe-colossali/src/main/java/com/chiappe/server/ModDamage.java e FartAttack.java, compattato.) Anche `source(key)` e `source(key, diretta, proprietario)` (`source(ModDamage.VOID, this, this.getOwner())` in Missile.java); le versioni con entità sono pubbliche grazie a fabric-transitive-access-wideners. Messaggi di morte (`DamageSource.getLocalizedDeathMessage`): con un'entità come fonte la chiave è `death.attack.<message_id>` con `%1$s` vittima e `%2$s` chi ha colpito (`.item` solo se tiene un oggetto rinominato); senza entità `death.attack.<message_id>`, o `.player` se c'è un kill credit.

```java
public static final GameRule<Integer> LENGTH = GameRuleBuilder.forInteger(6).range(2, 32).category(GameRuleCategory.PLAYER)
        .buildAndRegister(FiloRosso.id("length"));
public static final GameRule<Boolean> EVENTS = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER)
        .buildAndRegister(FiloRosso.id("events"));
// lettura: server.overworld().getGameRules().get(ModRules.LENGTH)   (oppure server.getGameRules().get(...))
```
(da mods/filo-rosso/src/main/java/com/filorosso/server/ModRules.java.) Nel lang `gamerule.<ns>.<nome>` e `gamerule.<ns>.<nome>.description`.

## 5. Dati: attachment e SavedData
```java
/** saved, kept on death, known by every client */
public static final AttachmentType<Link> LINK = AttachmentRegistry.create(FiloRosso.id("link"),
        b -> b.persistent(Link.CODEC).copyOnDeath().syncWith(Link.STREAM_CODEC, AttachmentSyncPredicate.all()));
/** not saved, known by every client */
public static final AttachmentType<Status> STATUS = AttachmentRegistry.create(FiloRosso.id("status"),
        b -> b.syncWith(Status.STREAM_CODEC, AttachmentSyncPredicate.all()));
public static Link link(Entity entity) { return entity.getAttachedOrElse(LINK, Link.NONE); }
```
(da mods/filo-rosso/src/main/java/com/filorosso/data/ModData.java, compattato.)
- Si scrive sul server con `player.setAttached(ModData.STATUS, new Status(...))`: ogni `setAttached` manda il valore ai client scelti dal predicato (`all()`, `targetOnly()`, `allButTarget()`); il client legge con `getAttached` / `getAttachedOrElse`. I valori sono record immutabili: si sostituiscono, non si modificano. Anche sul mondo: `server.overworld().getAttachedOrElse(ModData.TAKEN, Taken.EMPTY)` / `setAttached` (Disabilità, solo `persistent`).
- Rete: `StreamCodec.composite(ByteBufCodecs.VAR_LONG, Status::downedUntil, ByteBufCodecs.VAR_INT, Status::revive, Status::new)` (data/Status.java). Salvataggio: `RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.optionalFieldOf("partner").forGetter(Link::partner), Codec.INT.optionalFieldOf("color", 0).forGetter(Link::color), ...).apply(i, Link::new))` (data/Link.java): `optionalFieldOf` con un default, così i mondi vecchi si caricano. Disabilità salva le scelte per nome, non per numero (condition/Picks.java).

```java
public static final SavedDataType<CoupleBook> TYPE = new SavedDataType<>(FiloRosso.id("couples"), CoupleBook::new, CODEC, null);
public static CoupleBook get(MinecraftServer server) {
    return server.overworld().getDataStorage().computeIfAbsent(TYPE);
}
// dopo ogni modifica: book.setDirty();
```
(da mods/filo-rosso/src/main/java/com/filorosso/data/CoupleBook.java: `extends SavedData`, `CODEC` fatto con `RecordCodecBuilder`, quarto argomento (`DataFixTypes`) `null`.)

## 6. Pacchetti
```java
public record FartFx(int entity, int level) implements CustomPacketPayload {
    public static final Type<FartFx> TYPE = new Type<>(Chiappe.id("fart_fx"));
    public static final StreamCodec<ByteBuf, FartFx> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FartFx::entity, ByteBufCodecs.VAR_INT, FartFx::level, FartFx::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
// senza campi: public static final StreamCodec<ByteBuf, Fart> CODEC = StreamCodec.unit(INSTANCE);
public static void init() {   // dal main: serve sia al client sia al server
    PayloadTypeRegistry.serverboundPlay().register(Fart.TYPE, Fart.CODEC);
    PayloadTypeRegistry.clientboundPlay().register(FartFx.TYPE, FartFx.CODEC);
}
```
(da mods/chiappe-colossali/src/main/java/com/chiappe/net/Net.java, compattato.) Liste e mappe: `Candidate.CODEC.apply(ByteBufCodecs.list())`, `ByteBufCodecs.map(java.util.HashMap::new, UUIDUtil.STREAM_CODEC, ByteBufCodecs.VAR_INT)`, `ByteBufCodecs.optional(...)` (mods/filo-rosso/.../net/Net.java, data/Link.java).
```java
ServerPlayNetworking.registerGlobalReceiver(Net.Fart.TYPE, (payload, context) -> fart(context.player()));
// ...
Net.FartFx fx = new Net.FartFx(p.getId(), lv);
ServerPlayNetworking.send(p, fx);
for (ServerPlayer viewer : PlayerLookup.tracking(p)) {
    if (viewer != p && ServerPlayNetworking.canSend(viewer, Net.FartFx.TYPE)) { ServerPlayNetworking.send(viewer, fx); }
}
// client (ChiappeClient.java):
ClientPlayNetworking.registerGlobalReceiver(Net.FartFx.TYPE, (payload, context) ->
        FartFx.play(context.client(), payload.entity(), payload.level()));
ClientPlayNetworking.send(Net.Fart.INSTANCE);
```
(da mods/chiappe-colossali/src/main/java/com/chiappe/server/FartAttack.java, compattato.) `PlayerLookup.tracking(entity)` = chi vede l'entità (lei esclusa); anche `all(server)`, `around(level, pos, raggio)`. Il ricevitore client gira sul thread del client: può toccare `mc.level` e le schermate. Se arriva una schermata mentre ne è aperta un'altra, mettila in coda e aprila nel tick quando `mc.gui.screen() == null` (`pendingChoice`, `PROPOSALS` in FiloRossoClient.java).

## 7. Disegnare entità: render state, modelli, layer, pose
Il render è in due tempi: `extractRenderState(entity, state, partial)` copia dall'entità in un `*RenderState` quello che serve; `submit(state, poseStack, collector, camera)` mette in coda modelli e geometria nel `SubmitNodeCollector`. Minecraft disegna dopo e chiama `model.setupAnim(state)` in quel momento, con lo stato salvato: nel submit non c'è l'entità, e le pose vanno in `setupAnim(state)`.
```java
public class GraspRenderer extends EntityRenderer<Grasp, GraspRenderer.State> {
    private static final Identifier TEXTURE = FiloRosso.id("textures/entity/grasp.png");
    private static final RenderType GLOW = RenderTypes.eyes(FiloRosso.id("textures/entity/grasp_glow.png"));
    public static class State extends EntityRenderState { public float rise; /* ... */ }
    private final Model model;   // static class Model extends EntityModel<State>, sotto
    public GraspRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new Model(CubeModels.load(context.getResourceManager(), FiloRosso.id("geometry/grasp.json")));
        this.shadowRadius = 0.0F;
    }
    @Override public State createRenderState() { return new State(); }
    @Override public void extractRenderState(Grasp entity, State state, float partial) {
        super.extractRenderState(entity, state, partial);
        state.rise = entity.rise(partial);
    }
    @Override public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.scale(-1.25F, -1.25F, 1.25F);   // ...
        collector.submitModel(this.model, state, poseStack, this.model.renderType(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, -1, null,
                state.outlineColor);
        collector.submitModel(this.model, state, poseStack, GLOW, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1, null, EntityRenderState.NO_OUTLINE);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
// client: EntityRendererRegistry.register(ModEntities.GRASP, GraspRenderer::new);
```
(da mods/filo-rosso/src/client/java/com/filorosso/client/render/GraspRenderer.java, compattato; `FULL_BRIGHT = 0xF000F0`.)
- `submitModel(model, state, poseStack, renderType, luce, overlay, tinta (-1 = nessuna), uvMapping (null), outline)`. I `ModelPart` hanno la Y in giù: in un `EntityRenderer` semplice scala `(-s, -s, s)`.
- Il modello: `static class Model extends EntityModel<State>` con `super(baked.root(), RenderTypes::entityCutout)` e `setupAnim(State s)` che chiama prima `super.setupAnim(s)` (rimette tutte le parti a riposo) e poi le gira (`this.fingers[i].xRot = Mth.lerp(s.close, -30.0F, 28.0F) * D`, con `D = Mth.DEG_TO_RAD`).
- Mob con parti che brillano: `extends MobRenderer<Recisione, RecisioneRenderState, RecisioneModel>`, `super(context, model, 1.2F)` (ombra), `this.addLayer(new EyesLayer<RecisioneRenderState, RecisioneModel>(this) { public RenderType renderType() { return GLOW; } })`, `getTextureLocation(state)`, e se serve `setupRotations(state, poseStack, bodyRot, scale)`, `getFlipDegrees()`, `getBoundingBoxForCulling(entity, partial)` (RecisioneRenderer.java). `RecisioneRenderState extends LivingEntityRenderState`, che ha già `ageInTicks`, `walkAnimationPos/Speed`, `deathTime`, `hasRedOverlay`. Un mob come uno vanilla: `ServantRenderer extends ZombieRenderer` con un'altra texture.
- Modelli JSON a box UV (`CubeModels.bake`): `MeshDefinition` → `getRoot().addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d, new CubeDeformation(inflate), 1.0F / density, 1.0F / density), PartPose.offsetAndRotation(...))` → `LayerDefinition.create(mesh, texW, texH).bakeRoot()`. Modelli Blockbench `.bbmodel` (UV per faccia, animazioni): riusa `mods/chi-ride-perde/src/client/java/com/chiride/client/render/BbModel.java` (`BbModel.load(manager, id, "hitbox")`, `bb.bone("head")`, `bb.animation("idle").apply(secondi, peso)`), che crea `new ModelPart(List<ModelPart.Cube>, Map<String, ModelPart>)` con `ModelPart.Polygon`, poi `setInitialPose(...)` e `resetPose()`; da Blockbench a ModelPart la conversione è `(-x, -y, z)`. **Sodium**: sostituisce `ModelPart.Cube.compile` e ridisegna ogni cubo con le UV a scatola dei numeri del costruttore, ignorando `polygons`: un cubo con le UV per faccia deve essere una sottoclasse di `Cube` con un `compile` suo (`BbModel.Faces`, dal 30 dicembre 2026 in tutte le mod che usano `BbModel`). I cubi fatti con `texOffs`/`addBox` vanno bene così.

Layer sui giocatori:
```java
LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
    if (renderer instanceof AvatarRenderer<?> avatar) { helper.register(new ButtLayer(avatar)); }
});
// public class ButtLayer extends RenderLayer<AvatarRenderState, PlayerModel>, costruttore (RenderLayerParent<AvatarRenderState, PlayerModel> renderer):
@Override
public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
    ButtVisual v = state.getData(ButtVisual.KEY);
    if (v == null || v.skin == null || state.isInvisible || state.isSpectator) { return; }
    int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);   // ...
    poseStack.pushPose();
    this.getParentModel().root().translateAndRotate(poseStack);
    this.getParentModel().body.translateAndRotate(poseStack);
    poseStack.translate(0.0F, 12.0F / 16.0F, 2.0F / 16.0F);
    collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(v.skin), (pose, buffer) -> {
        // ... per ogni vertice (4 per quad):
        buffer.addVertex(pose, x, y, z).setColor(argb).setUv(u, vv).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    });
    poseStack.popPose();
}
```
(da mods/chiappe-colossali/src/client/java/com/chiappe/client/ChiappeClient.java e ButtLayer.java, accorciato.) La skin del giocatore: `state.skin.body().texturePath()` (Cheeks.java). Un modello intero su un osso: `getParentModel().getHead().translateAndRotate(poseStack)` e `collector.submitModel(model, state, poseStack, RenderTypes.entityTranslucent(model.texture), light, overlay, -1, null, state.outlineColor)` con `AccessoryModel extends Model<AvatarRenderState>` (mods/disabilities/.../render/ConditionLayer.java).

I dati per il layer passano dal render state:
```java
public static final RenderStateDataKey<ButtVisual> KEY = RenderStateDataKey.create(() -> "chiappe:cheeks");
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL"))
    private void chiappe$extract(Avatar entity, AvatarRenderState state, float partial, CallbackInfo ci) {
        Cheeks.extract(entity, state, partial);   // state.setData(ButtVisual.KEY, v), oppure null
    }
}
```
(da mods/chiappe-colossali/src/client/java/com/chiappe/client/ButtVisual.java e mixin/AvatarRendererMixin.java.) `setData`/`getData` vengono da `FabricRenderState`, che Fabric aggiunge a ogni `EntityRenderState`. Il descrittore completo serve perché nel bytecode ci sono anche i metodi bridge (`AvatarRenderer` ha tre `extractRenderState`, `PlayerModel` tre `setupAnim`). Altri punti di `AvatarRenderer` (mods/disabilities/.../mixin/AvatarRendererMixin.java): `getRenderOffset(AvatarRenderState)` RETURN (abbassa il corpo), `setupRotations(AvatarRenderState, PoseStack, float, float)` TAIL (dondola), `submitNameDisplay(...)` TAIL con `collector.submitNameTag(poseStack, attachment, 0, testo, !state.isDiscrete, state.lightCoords, camera)` (fumetto sopra il nome).

Pose del giocatore:
```java
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void disabilities$pose(AvatarRenderState state, CallbackInfo ci) {
        Poses.apply((PlayerModel) (Object) this, state);
    }
}
// Poses.apply: Visuals v = s.getData(Visuals.KEY); if (v.has(Condition.OBESITY)) { m.body.xScale = 1.55F; m.rightArm.zRot += 0.18F; m.head.y += 0.6F; }
```
(da mods/disabilities/src/client/java/com/disabilities/client/mixin/PlayerModelMixin.java e render/Poses.java.) Parti: `head`, `body`, `rightArm`, `leftArm`, `rightLeg`, `leftLeg`, con `xRot/yRot/zRot`, `x/y/z`, `xScale/yScale/zScale`, `visible`. Il modello è uno solo per tutti i giocatori: quello che cambia per uno passa dal suo stato.

## 8. Nel mondo, HUD, schermate
```java
LevelRenderEvents.COLLECT_SUBMITS.register(ThreadRenderer::submit);
private static void submit(LevelRenderContext context) {
    Vec3 camera = context.levelState().cameraRenderState.pos;
    PoseStack poseStack = context.poseStack();
    // ...
    context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEXTURE), (pose, buffer) -> {
        // vertici relativi alla telecamera: p.subtract(camera)
        buffer.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
    });
}
```
(da mods/filo-rosso/src/client/java/com/filorosso/client/render/ThreadRenderer.java, accorciato.) Luce: `LightCoordsUtil.getLightCoords(level, BlockPos.containing(p))`; tick parziale: `mc.getDeltaTracker().getGameTimeDeltaPartialTick(false)`. Un modello nel mondo come se fosse sul giocatore (sedia in prima persona): `poseStack.translate(x - camera.x, ...)`, `rotateDegrees(Axis.YP, 180.0F - bodyRot)`, `scale(-1, -1, 1)`, `scale(0.9375F, ...)`, `translate(0, -1.501F, 0)` come fa vanilla, poi `context.submitNodeCollector().submitModel(...)` (mods/disabilities/.../render/FirstPersonAids.java).

HUD, due modi. Elemento di Fabric, che sparisce con F1 come il mirino: `HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, Chiappe.id("fart_cooldown"), CooldownHud::extract)` con `static void extract(GuiGraphicsExtractor g, DeltaTracker delta)` che usa `g.guiWidth()`, `g.guiHeight()`, `g.fill(...)` (mods/chiappe-colossali/src/client/java/com/chiappe/client/ChiappeClient.java e CooldownHud.java). Quello che deve restare anche con F1 (effetti sullo schermo, "a terra") si disegna da un mixin su `Hud`:
```java
@Mixin(Hud.class)
public abstract class HudMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V", at = @At("TAIL"))
    private void filorosso$couple(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
        if (!(Minecraft.getInstance().gui.screen() instanceof LevelLoadingScreen)) { CoupleHud.draw(graphics, delta); }
    }
}
```
(da mods/filo-rosso/src/client/java/com/filorosso/client/mixin/HudMixin.java, compattato; Disabilità usa anche `HEAD`, per stare sotto l'HUD vanilla. Dentro nascondi a mano quello che non deve vedersi, con `mc.gui.hud.isHidden()` o `mc.debugEntries.isOverlayVisible()`.)
```java
g.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 0, 0, g.guiWidth(), g.guiHeight(), texW, texH, texW, texH, color);
g.pose().pushMatrix();
g.pose().translate(w / 2.0F, h / 2.0F - 20 + bob);
g.pose().scale(3.0F, 3.0F);
g.centeredText(mc.font, Component.literal(z), 0, 0, ARGB.color(k, 0xFFAAC8FF));
g.pose().popMatrix();
g.fill(0, 0, w, h, ARGB.black(k * 0.97F));
```
(da mods/disabilities/src/client/java/com/disabilities/client/hud/Overlays.java.) `blit(pipeline, tex, x, y, u, v, larghezza, altezza, srcLarg, srcAlt, texLarg, texAlt, colore)` stira il pezzo `(u, v, srcLarg, srcAlt)` su `larghezza × altezza`. `pose()` è un `Matrix3x2fStack` (2D). Altri: `text(font, comp, x, y, colore)`, `fillGradient(x0, y0, x1, y1, c1, c2)`, `outline(x, y, w, h, colore)`. Colori ARGB: un testo con alfa 0 non viene disegnato, quindi `0xFFRRGGBB` o `ARGB.color(alfa, rgb)`, `ARGB.white(a)`, `ARGB.black(a)`.

Schermate (`extends Screen`, mods/filo-rosso/src/client/java/com/filorosso/client/screen/ProposalScreen.java): costruttore `super(Component.translatable("filorosso.proposal.title"))`; in `init()` i bottoni con `this.addRenderableWidget(Button.builder(testo, b -> this.answer(false)).bounds(x, y, 120, 20).build())`; `isPauseScreen()` → `false` (multiplayer); `tick()`; `extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)` disegna (`g.fill`, `g.outline`, `g.centeredText(this.font, ...)`) e finisce con `super.extractRenderState(g, mouseX, mouseY, a)`, che disegna i bottoni. Input:
```java
@Override
public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
    Condition c = this.cardAt(event.x(), event.y());
    if (c != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
        this.toggle(c);
        return true;
    }
    return super.mouseClicked(event, doubleClick);
}
@Override
public boolean keyPressed(KeyEvent event) {
    if (event.isEscape()) { return true; }   // e shouldCloseOnEsc() → false: la scelta non si chiude
    return super.keyPressed(event);   // ...
}
```
(da mods/disabilities/src/client/java/com/disabilities/client/screen/ChooserScreen.java, compattato.) Altro: `isInGameUi()` (GestureScreen.java); faccia di un giocatore con `PlayerFaceExtractor.extractRenderState(g, skin, x, y, size, color)` e skin da `connection.getPlayerInfo(id).getSkin()` (filo-rosso/.../screen/Screens.java); togliere bottoni vanilla con `ScreenEvents.AFTER_INIT` + `Screens.getWidgets(screen).removeIf(...)` (DisabilitiesClient.java).

## 9. Particelle, post effect, risorse
```java
public static final SimpleParticleType GAS = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Chiappe.id("gas"),
        FabricParticleTypes.simple(true));   // true = overrideLimiter
// client: ParticleProviderRegistry.getInstance().register(ModParticles.GAS, GasParticle.Provider::new);
public class GasParticle extends SingleQuadParticle {
    GasParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.xd = xd;   // ... friction, gravity, lifetime, quadSize, setColor, setAlpha, roll
    }
    @Override protected Layer getLayer() { return Layer.TRANSLUCENT; }
    public static class Provider implements ParticleProvider<SimpleParticleType> {   // costruttore (SpriteSet sprites)
        @Override public Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z,
                                                 double xd, double yd, double zd, RandomSource random) {
            return new GasParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
```
(da mods/chiappe-colossali/src/main/java/com/chiappe/ModParticles.java, ChiappeClient.java e GasParticle.java, compattato.) `assets/chiappe/particles/gas.json` = `{"textures": ["chiappe:gas_0", ..., "chiappe:gas_3"]}`, immagini in `textures/particle/gas_N.png`. Farle nascere sul client: `mc.particleEngine.createParticle(ModParticles.GAS, x, y, z, vx, vy, vz)` (restituisce la particella), `level.addParticle(...)`, `level.addAlwaysVisibleParticle(ParticleTypes.EXPLOSION_EMITTER, true, ...)`; dal server `level.sendParticles(tipo, x, y, z, quante, dx, dy, dz, velocità)`; polvere colorata `new DustParticleOptions(0x6a0a10, 1.6F)` (colore RGB intero).

Post effect: `assets/<ns>/post_effect/<nome>.json` (id `<ns>:<nome>`), shader in `assets/<ns>/shaders/post/<nome>.fsh`.
```json
{ "targets": { "swap": {} },
  "passes": [
    { "vertex_shader": "minecraft:core/screenquad", "fragment_shader": "disabilities:post/grayscale",
      "inputs": [ { "sampler_name": "In", "target": "minecraft:main" } ], "output": "swap",
      "uniforms": { "GrayConfig": [ { "name": "Amount", "type": "float", "value": 1.0 } ] } },
    { "vertex_shader": "minecraft:core/screenquad", "fragment_shader": "minecraft:post/blit",
      "inputs": [ { "sampler_name": "In", "target": "swap" } ], "output": "minecraft:main",
      "uniforms": { "BlitConfig": [ { "name": "ColorModulate", "type": "vec4", "value": [1.0, 1.0, 1.0, 1.0] } ] } } ] }
```
(da mods/disabilities/src/main/resources/assets/disabilities/post_effect/grayscale.json, compattato.) Lo shader: `#version 330`, `#extension GL_ARB_separate_shader_objects : require`, `uniform sampler2D InSampler;` (il sampler `"In"`), `layout(location = 0) in vec2 texCoord;`, `layout(std140) uniform SamplerInfo { vec2 OutSize; vec2 InSize; };`, `layout(std140) uniform GrayConfig { float Amount; };`, `layout(location = 0) out vec4 fragColor;` (shaders/post/grayscale.fsh). Con `"use_depth_buffer": true` arriva `DepthSampler` (e `DepthSize` in `SamplerInfo`): la profondità è **rovesciata**, 1 = vicino, distanza ≈ `0.05 / depth` (myopia.fsh). Shader vanilla riusabili: `minecraft:post/box_blur` (`BlurConfig`: `BlurDir`, `Radius`; tears.json), `minecraft:post/blit`.

**Attenzione**: negli shader dei post effect `#moj_import` **non funziona** ("invalid directive: moj_import"), e un post effect che non compila fa scattare il "recupero" delle risorse (`ShaderManager.tryTriggerRecovery`): **il giocatore viene buttato fuori dal server**, sulla schermata del titolo. Per avere il tempo (`GameTime` = (tick del giorno + partial) / 24000, quindi in secondi `GameTime * 1200`) copia nello shader il blocco `layout(std140) uniform Globals { ivec3 CameraBlockPos; float GlintAlpha; vec3 CameraOffset; float GameTime; vec2 ScreenSize; int MenuBlurRadius; int UseRgss; };` (ogni passata lo riceve da `RenderSystem.bindDefaultUniforms`); le onde devono stare un numero intero di volte in 1200 secondi, se no ogni 20 minuti l'effetto salta (strabismus.fsh di Disabilità). Prova sempre un post effect nuovo **in OpenGL e in Vulkan** prima di consegnare.
```java
@Inject(method = "update", at = @At("TAIL"))
private void disabilities$postEffects(DeltaTracker deltaTracker, CallbackInfo ci) {
    GameRenderer self = (GameRenderer) (Object) this;
    if (Me.has(Condition.MYOPIA)) { self.getRequestedPostEffects().add(DISABILITIES_MYOPIA); }   // sul mondo, sotto la GUI
}
/** Achromatopsia: black and white over everything, inventory included (after the GUI is drawn). */
@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;endFrame()V", shift = At.Shift.AFTER))
private void disabilities$grayscale(CallbackInfo ci) {
    // ... (in try/catch: se fallisce una volta, si spegne)
    PostChain chain = this.minecraft.getShaderManager().getPostChain(DISABILITIES_GRAYSCALE, LevelTargetBundle.MAIN_TARGETS);
    if (chain != null) { chain.process(this.mainRenderTarget, this.resourcePool); }   // @Shadow @Final RenderTarget e CrossFrameResourcePool
}
```
(da mods/disabilities/src/client/java/com/disabilities/client/mixin/GameRendererMixin.java, compattato.)

Risorse lette dalla mod (modelli JSON sostituibili con un resource pack): `public final class Accessories implements ResourceManagerReloadListener` con `onResourceManagerReload(ResourceManager manager)` che fa `manager.getResource(Disabilities.id("accessories/" + name + ".json"))` → `resource.get().openAsReader()` → `JsonParser.parseReader(reader)`, registrata nel client con `ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(Accessories.ID, Accessories.INSTANCE)` (mods/disabilities/.../render/Accessories.java, DisabilitiesClient.java). I renderer di Filo Rosso invece leggono il loro modello nel costruttore da `context.getResourceManager()`. Font con icone: `assets/<ns>/font/<nome>.json` con provider `bitmap` e caratteri U+E000…, usati con `Component.literal(glifo).withStyle(Style.EMPTY.withFont(new FontDescription.Resource(FiloRosso.id("icons"))).withColor(rgb))` (mods/filo-rosso/src/main/java/com/filorosso/util/Text.java).

## 10. Comandi ed eventi
```java
CommandRegistrationCallback.EVENT.register((dispatcher, ctx, selection) -> register(dispatcher));
private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
    java.util.function.Predicate<CommandSourceStack> op = Commands.hasPermission(Commands.LEVEL_GAMEMASTERS);
    dispatcher.register(Commands.literal("filo")
            .executes(c -> mine(c.getSource()))
            .then(Commands.literal("lega").requires(op)
                    .then(Commands.argument("primo", EntityArgument.player())
                            .then(Commands.argument("secondo", EntityArgument.player())
                                    .executes(c -> tie(c.getSource(), EntityArgument.getPlayer(c, "primo"), EntityArgument.getPlayer(c, "secondo")))))));
}
```
(da mods/filo-rosso/src/main/java/com/filorosso/server/FiloCommand.java, accorciato.) Risposta: `source.sendSuccess(() -> Component.translatable(...), false)`; errore: `throw new SimpleCommandExceptionType(Component.translatable(key, args)).create()`; suggerimenti: `SuggestionProvider<CommandSourceStack>` con `SharedSuggestionProvider.suggest(nomi, builder)`; giocatore: `source.getPlayerOrException()`.

Eventi usati (argomenti come nel codice):
- `ServerTickEvents.END_SERVER_TICK` `(server)`: Filo Rosso chiude tutto in `try/catch (RuntimeException e)` e registra l'errore invece di far cadere il server. `ServerLifecycleEvents.SERVER_STARTED` `(server)`.
- `ServerPlayConnectionEvents.JOIN` `(handler, sender, server)` / `DISCONNECT` `(handler, server)`, il giocatore è `handler.player`. `ServerPlayerEvents.AFTER_RESPAWN` `(oldPlayer, newPlayer, alive)` (`alive` falso = è morto).
- `ServerLivingEntityEvents.ALLOW_DAMAGE` `(entity, source, amount)` → `false` annulla; `AFTER_DAMAGE` `(entity, source, baseTaken, taken, blocked)`; `ALLOW_DEATH` `(entity, source, amount)` → `false` = non muore (il "a terra" di Revive.java). `ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY` `(level, killer, killed, source)`; `ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL` `(player, origin, destination)`.
- `UseEntityCallback` / `AttackEntityCallback` `(player, level, hand, entity, hit)`, `UseItemCallback` `(player, level, hand)`, `UseBlockCallback` `(player, level, hand, hit)` → `InteractionResult.PASS/SUCCESS/FAIL`.
- `ServerMessageEvents.ALLOW_CHAT_MESSAGE` `(message, sender, type)` → `false` blocca; `ServerMessageDecoratorEvent.EVENT.register(ServerMessageDecoratorEvent.CONTENT_PHASE, (sender, message) -> Component)` cambia il testo (la dislessia, Speech.java).
- Client: `ClientTickEvents.END_CLIENT_TICK` `(mc)`; `ClientPlayConnectionEvents.JOIN` `(handler, sender, client)` / `DISCONNECT` `(handler, client)` (qui si azzera tutto lo stato statico del client); `ClientLifecycleEvents.CLIENT_STARTED` `(client)`; `ClientSendMessageEvents.ALLOW_CHAT` `(message)` / `ALLOW_COMMAND` `(command)`; `ScreenEvents.AFTER_INIT` `(client, screen, width, height)`.

## 11. Camera, culling, inventario e altri mixin
```java
/** Screen shake of the big farts, added where vanilla tilts the view when you get hurt. */
@Inject(method = "bobHurt", at = @At("TAIL"))   // @Mixin(GameRenderer.class)
private void chiappe$shake(CameraRenderState cameraState, PoseStack poseStack, CallbackInfo ci) {
    Shake.apply(poseStack);
}
// Shake.apply: float amount = strength * left * mc.options.screenEffectScale().get().floatValue();
//              poseStack.rotateDegrees(Axis.ZP, amount * (Mth.sin(t * 2.1F) + 0.5F * Mth.sin(t * 5.3F + 1.0F)));
```
(da mods/chiappe-colossali/src/client/java/com/chiappe/client/mixin/GameRendererMixin.java e Shake.java; tick parziale lì dentro: `cameraState.cameraEntityPartialTicks`.) FOV: mixin su `Camera`, `@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)` con `(float partialTicks, CallbackInfoReturnable<Float> cir)` → `cir.setReturnValue(cir.getReturnValueF() * factor)` (mods/disabilities/.../mixin/CameraMixin.java).

Distanza della terza persona, decisa dal server: `AttributeInstance camera = p.getAttribute(Attributes.CAMERA_DISTANCE); camera.removeModifier(CAMERA); camera.addTransientModifier(new AttributeModifier(CAMERA, extra, AttributeModifier.Operation.ADD_VALUE));` (mods/chiappe-colossali/src/main/java/com/chiappe/server/LevelSync.java). Stesso schema per `SCALE`, `MOVEMENT_SPEED`, `JUMP_STRENGTH`, `BLOCK_INTERACTION_RANGE`, `SAFE_FALL_DISTANCE`... con `addOrUpdateTransientModifier` e `Operation.ADD_MULTIPLIED_TOTAL` (mods/disabilities/.../server/Body.java).

Culling e inventario:
```java
@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)   // @Mixin(EntityRenderer.class)
private void chiappe$bigCheeks(Entity entity, Frustum culler, double camX, double camY, double camZ, float partialTicks,
                               CallbackInfoReturnable<Boolean> cir) {
    AABB box = player.getInterpolatedBoundingBox(partialTicks).inflate(2.4 * r);   // ... più la distanza massima
    cir.setReturnValue(culler.isVisible(box));
}
@Inject(method = "extractEntityInInventoryFollowsMouse", at = @At("HEAD"))   // @Mixin(InventoryScreen.class); a RETURN rimette false
private static void chiappe$start(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int size, float offsetY,
                                  float mouseX, float mouseY, LivingEntity entity, CallbackInfo ci) {
    Cheeks.inGui = true;   // nel riquadro dell'inventario le chiappe vengono rimpicciolite
}
```
(da mods/chiappe-colossali/src/client/java/com/chiappe/client/mixin/EntityRendererMixin.java e InventoryScreenMixin.java, accorciato.) Per un renderer tuo basta `getBoundingBoxForCulling` (RecisioneRenderer.java); per un proiettile visto da lontano `shouldRenderAtSqrDistance(double)` nell'entità (Missile.java).

Spingere un giocatore dal server (il movimento dei giocatori è del client): `p.setDeltaMovement(v); p.connection.send(new ClientboundSetEntityMotionPacket(p)); p.syncVelocity = true;` (`fling` in mods/chiappe-colossali/src/main/java/com/chiappe/server/FartAttack.java); per i mob basta `e.push(vec)`.

Altri bersagli di mixin che funzionano:
- `DebugScreenOverlay.extractRenderState(GuiGraphicsExtractor)` HEAD cancellabile e `KeyboardHandler.keyPress(long, int, KeyEvent)` HEAD con `options.keyDebugOverlay.matches(event)`: F3 bloccato (Disabilità).
- `FogRenderer.setupFog(Camera, int, DeltaTracker, float, ClientLevel)` RETURN → `FogData` (`environmentalStart/End`, `renderDistanceStart/End`, `skyEnd`, `cloudEnd`, `color`); `Camera.extractRenderState(CameraRenderState, DeltaTracker)` TAIL con `cameraState.entityRenderState.doesMobEffectBlockSky = true` (niente cielo) (Disabilità).
- `SoundEngine.play(Lnet/minecraft/client/resources/sounds/SoundInstance;)Lnet/minecraft/client/sounds/SoundEngine$PlayResult;` HEAD → `PlayResult.NOT_STARTED` (sordo); `Font.prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;` con `@ModifyVariable(at = @At("HEAD"), argsOnly = true)`: passa di lì tutto il testo disegnato, menu compresi (dislessia).
- `KeyboardInput.tick` TAIL, in un mixin che `extends ClientInput`: `this.keyPresses = new Input(k.forward(), k.backward(), k.left(), k.right(), false, k.shift(), false)` (niente salto né corsa, Filo Rosso). `MouseHandler.turnPlayer(double)` HEAD cancellabile; `Minecraft.startAttack()` / `continueAttack(boolean)` / `startUseItem()` HEAD cancellabili (Disabilità).
- Comuni: `@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)` su `LivingEntity` con firma `(float amount, ServerLevel level, DamageSource source)`, più `heal` HEAD (Filo Rosso); `Player.getDisplayName()` RETURN per un'icona dopo il nome (sopra la testa, in chat, nei messaggi di morte) e `PlayerTabOverlay.getNameForDisplay(PlayerInfo)` per la lista Tab; `Player.updatePlayerPose` HEAD con `setPose(Pose.SWIMMING)` (a terra); `ServerGamePacketListenerImpl.getMaximumFlyingTicks(Entity)` RETURN → `Integer.MAX_VALUE` (niente kick per volo a chi è appeso) **e `aboveGroundTickCount = 0`** (`@Shadow private int`): il conto va avanti anche mentre il limite è infinito, e chi viene lasciato andare sarebbe buttato fuori nello stesso istante, prima ancora di cominciare a cadere (Vincoli, Catena 1.0.1).

## 12. Trappole
- **Mouse**: `MOUSE_BUTTON_LEFT == 1`, mai 0. Prova le schermate con clic veri (`xdotool`), non chiamando i metodi: in Disabilità 1.0.0 i test passavano e le carte non si cliccavano.
- **G** è di vanilla (`key.quickActions`); `KEY_0` vale 39, non `KEY_1 - 1`.
- **Render differito**: nel `submit` non c'è l'entità e il modello si mette in posa dopo, con `setupAnim(state)`. Quello che serve passa dal render state (`RenderStateDataKey` riempito con un mixin TAIL su `extractRenderState`); le pose dei giocatori vanno in `PlayerModel.setupAnim`.
- `submitModelPart(part, ...)` diventa `submitModel(new Model.Simple(part), Unit, ...)`, il cui `setupAnim` non fa niente: la `ModelPart` viene letta **quando si disegna**, dopo tutti i submit. Se ruoti delle ossa di un modello condiviso per ogni giocatore (punte di un cappello, catene) vince l'ultimo giocatore: fai un `Model<float[]>` (o un record) che nel suo `setupAnim(stato)` fa `resetPose()` e applica le rotazioni dello stato, e passalo con `collector.submitModel(model, stato, poseStack, renderType, luce, overlay, EntityRenderState.NO_OUTLINE)` (Punizioni, `OutfitsLayer.Piece`).
- **Mixin**: con `defaultRequire: 1` un bersaglio sbagliato fa crashare all'avvio: dopo ogni mixin nuovo avvia il gioco una volta. Per i metodi generici o sovraccarichi (`extractRenderState`, `setupAnim`, `submitNameDisplay`, `prepareText`, `SoundEngine.play`) scrivi il descrittore completo.
- **HUD**: gli elementi di `HudElementRegistry` spariscono con F1; per gli effetti che non si devono poter togliere usa il mixin su `Hud` (ed escludi `LevelLoadingScreen`). Un testo con alfa 0 non si vede.
- **Il modello del giocatore è disegnato a 15/16** (0,9375): le misure in blocchi vanno divise per 0,9375 (`MODEL_SCALE` in ButtLayer, i -4/16 × 0,9375 della sedia).
- **`entityCutoutCull`** scarta le facce girate al contrario: tieni l'ordine dei vertici che guarda fuori (commento in `ButtLayer.sphere`).
- **`tickCount` del server e del client non coincidono**: misura il tempo di un'azione da quando ogni lato vede cambiare il dato (`onSyncedDataUpdated`), e scrivi ogni volta un valore nuovo (`DATA_ACTION_START`), così la stessa azione due volte di fila riparte anche sui client (Recisione.java).
- **Ricarica dei colpi**: nei 10 tick dopo un colpo (`damageCooldownTime > 10`) un colpo nuovo conta solo per quanto supera il precedente; per colpi multipli voluti metti prima `p.damageCooldownTime = 0` (la frusta di Recisione).
- **Danno perso davvero**: per la vita condivisa Filo Rosso salva la vita in un mixin HEAD su `hurtServer` e la confronta in `AFTER_DAMAGE`, così conta quello che resta dopo armatura, resistenza e assorbimento (SharedLife.java).
- **Ender Dragon**: danno pieno solo su testa e collo (`dragon.hurt(level, dragon.head, source, danno)`), sulle altre parti `danno / 4 + min(danno, 1)`; lo ferisce solo una fonte con un giocatore o un tipo nel tag `minecraft:always_hurts_ender_dragons`. Ha 200 di vita.
- **Client senza mod**: manda pacchetti solo se `ServerPlayNetworking.canSend(...)`. Le mod che senza client non hanno senso aspettano fino a 100 tick dal JOIN che `canSend` diventi vero, poi `player.connection.disconnect(Component.literal("Questo mondo usa la mod ...: installala (con Fabric API) per entrare. ..."))` (Joining.java, Chooser.java).
- **Movimento**: il server non muove i giocatori. La fisica del filo è sul client (ogni client muove solo il suo giocatore), con al massimo 0,9 blocchi di correzione per tick e 10 tick di attesa dopo un teletrasporto: senza questi limiti un teletrasporto lanciava il partner (ThreadPhysics.java). Chi è appeso va escluso dal controllo del volo (`getMaximumFlyingTicks` più `aboveGroundTickCount = 0`) e dal danno da caduta (`resetFallDistance()`).
- **Grafica su Windows**: con certi driver NVIDIA il gioco crasha in OpenGL mentre carica (`0xC0000005`). Filo Rosso fa partire "Predefinita" in Vulkan (`PreferredGraphicsApiMixin`, `GraphicsFallback`, `MinecraftStartMixin`, più `ClientLifecycleEvents.CLIENT_STARTED.register(client -> GraphicsFallback.started())`): copia quei pezzi se una mod nuova deve essere sicura per l'utente.
- **Post shader**: la profondità è rovesciata (1 = vicino); un effetto che deve coprire anche l'inventario va applicato dopo `GuiRenderer.endFrame()`, non con `getRequestedPostEffects()`.
- **Bagliori (`RenderTypes.eyes`)**: in 26.3 la pipeline `EYES` mescola con l'**alfa** (`BlendFunction.TRANSLUCENT`), non è additiva. Una texture "da bagliore" nera ai bordi (pensata per sommarsi) di giorno disegna strisce scure: fai la texture bianca con l'alfa che sfuma (`glow_line.png` di Filo Rosso) e metti la dissolvenza nell'alfa del colore dei vertici (`ARGB.color(alfa, rgb)`), non scurendo l'RGB. Le texture glow dei modelli (sfondo trasparente) vanno bene così.
- **Tasti tenuti nelle schermate**: quando tieni premuto un tasto il sistema ripete la pressione, e con una schermata aperta ogni ripetizione arriva a `keyPressed` (in KeyboardHandler l'azione 2 passa dallo stesso ramo della 1). Una ruota "tieni premuto B, punta e lascia" che si chiudeva premendo di nuovo B si apriva e chiudeva da sola: ignora il tasto finché non è stato lasciato almeno una volta (`letGo = !WHEEL.isDown()` quando la schermata nasce) e in `keyReleased` non restituire `true`, se no vanilla non fa `KeyMapping.set(key, false)` e il tasto resta giù (WheelScreen.java).
- **Due giocatori lanciati insieme dal server**: ogni client vede l'altro giocatore con 2-3 tick di ritardo. La fisica del filo sul client, durante la Fionda, vedeva il partner ancora a terra e tirava indietro chi volava (salto da 12 blocchi ridotto a 5): durante un lancio comune sospendi i vincoli tra i due (ThreadPhysics salta la coppia finché `Powers.slinging`).
- **`UseBlockCallback` gira su tutti e due i lati**: se il client risponde `PASS` per un blocco speciale (la luce fantasma del Teatro), dopo prova a usare l'oggetto in mano e manda anche quel pacchetto: il server avvia lo spettacolo e poi usa il Cuore d'oro. Riconosci il blocco anche sul client e rispondi `SUCCESS` (Stage.java). Allo stesso modo blocchi rotti e piazzati in un'area protetta: `AttackBlockCallback` e `UseBlockCallback` con `FAIL` su tutti e due i lati, `PlayerBlockBreakEvents.BEFORE` solo sul server.
- **Particelle intorno al proprio corpo**: `sendParticles` le manda a tutti, anche al giocatore intorno a cui nascono; in prima persona una scintilla a un palmo dagli occhi diventa un quadrato enorme che copre un angolo dello schermo. Quelle che servono agli altri (aure, scie) mandale con l'overload per giocatore `level.sendParticles(destinatario, particella, false, false, x, y, z, n, dx, dy, dz, velocità)` a tutti tranne lui (Filo Rosso `util/Fx.forOthers`).
- **Attachment**: sono record immutabili, e senza un `setAttached` di un valore nuovo i client non vedono niente. Gli altri giocatori lo vedono solo con `AttachmentSyncPredicate.all()` (o `allButTarget()`); l'XP degli altri giocatori in vanilla non arriva ai client, per questo Chiappe copia il livello in un attachment.

- **Strutture `.nbt` scritte da uno script** (il relitto di Naufraghi 2.0): nella palette di un template ogni stato si scrive con le chiavi **`id`** e **`properties`** (minuscole), come fa `NbtUtils.writeBlockState`. Con le vecchie `Name`/`Properties` `NbtUtils.readBlockState` non trova niente e **ogni blocco diventa aria, senza un errore nel log**: `placeInWorld` "riesce" e al posto della nave resta il buco. Dopo aver messo una struttura controlla quanti blocchi ci sono davvero (`Wreck.place` lo scrive nel log). I block entity (`LootTable`, `LootTableSeed`) restano come prima. Nelle region file di 26.3 la palette dei chunk è una lista di stringhe (`"minecraft:stone"`), o di composti `{"id", "properties"}` quando ci sono proprietà (le stringhe in una lista mista diventano `{"": "minecraft:x"}`).
- **Template messi sott'acqua** (il relitto dei pirati di Naufraghi 2.1): l'acqua stacca i blocchi del tag `BlockTags.WASHED_AWAY_BY_FLUIDS` (tappeti, teschi, candele, binari, bottoni, torce a muro, vasi, piantine, coralli...) che non sono `LiquidBlockContainer` (`FlowingFluid.canHoldAnyFluid`): al primo tick dopo `placeInWorld` vengono a galla come oggetti. Vanno trasformati in acqua subito dopo averlo piazzato (`Pirates.washAway`). E dopo `placeInWorld` vanilla rifà la forma di ogni blocco: leve, torce e scale appoggiate a un blocco che non le regge spariscono subito.
- **Un chunk che si sta ancora generando**: `ChunkSource.hasChunk`, `Level.hasChunk` e `Level.isLoaded` sono veri appena il chunk ha un ticket, anche se è ancora a metà generazione; il primo `getBlockState` lì ferma il thread del server finché non è pronto (le isole di Naufraghi fermavano il server fino a 5 secondi). Per sapere se un chunk è pronto: `level.getChunkSource().getChunkNow(x, z) != null`.
- **Niente `ItemStack` negli inizializzatori statici delle classi del client** che vengono caricate mentre si caricano le risorse (i renderer): "Components not bound yet", vanilla scarta i pacchetti di risorse ("Caught error loading resourcepacks") e con `quickPlayMultiplayer` il client resta sulla schermata del titolo. Creali quando servono.
- **Nomi cambiati**: la catena è `minecraft:iron_chain`; `polished_andesite_wall` non esiste. Prima di scrivere un id di blocco in un file generato, controllalo tra i blockstate del jar del client.
- **Loot table**: in 26.3 una entry o un pool ha `"condition"` (una sola: un oggetto con `"type"`, o il nome di un predicato come `"minecraft:tool/can_silk_touch"`; più di una dentro `{"type": "minecraft:all_of", "terms": [...]}`) e `"modifier"` (una funzione o una lista); le funzioni si scelgono con `"type"`, non con `"function"`. Le chiavi vecchie (`conditions`, `functions`, `function`) vengono **ignorate senza errori**: la tabella si carica, ma le quantità, la cottura col fuoco, il saccheggio e il tocco di velluto spariscono (ogni entry dà un oggetto solo). L'unico segnale nel log è `Unreachable entry!` quando un figlio di `alternatives` perde la condizione. Nei predicati delle entità le sotto-chiavi hanno il prefisso: `"predicate": {"minecraft:flags": {"is_on_fire": true}}`. Copia sempre la forma da una tabella vanilla del jar (`data/minecraft/loot_table/`), e dopo prova con `/loot give <giocatore> loot <tabella>` e `/loot give <giocatore> mine <x y z> <attrezzo>`.
- **Cornici (`ItemFrame`) messe da codice**: una cornice in una cella che non è aria, o senza un blocco solido dietro, cade al primo controllo (`survives()`) e lascia l'oggetto: controlla `frame.survives()` prima di `addFreshEntity` e scrivi un errore nel log. Nelle prove `facetype` della mod di test confronta con `EntityType.toString()`, che è la chiave di traduzione (`entity.naufraghi.tobia`), non l'id: si scrive `facetype naufraghi.tobia`.

## 12b. Dimensioni, oggetti da indossare, descrizioni (Filo Rosso 1.1.0)
- **Una dimensione sua** (il Teatro): `data/<mod>/dimension_type/<nome>.json` (in 26.3 con `"attributes"`, per esempio regole del letto, nebbia, colore del cielo, `"skybox": "none"`, `"cardinal_light": "nether"`), `data/<mod>/worldgen/biome/<nome>.json` (niente spawn, liste di feature vuote) e `data/<mod>/dimension/<nome>.json` con generatore `minecraft:flat` vuoto (`layers: []`, `features: false`); il mondo si costruisce da codice la prima volta che qualcuno entra (`Theatre.ensureBuilt`, con una versione salvata in un `SavedData` per ricostruirlo se cambia). Una dimensione in più fa segnare il mondo come "sperimentale": `WorldDimensionsMixin` su `checkStability` (come in Sotto la Bedrock). Teletrasporto: `player.teleportTo(level, x, y, z, Set.of(), yaw, pitch, true)`; per tornare indietro salva la posizione in un attachment persistente con `copyOnDeath()` (`Home`), e se manca usa `server.getRespawnData()` (`dimension()`, `pos()`, `yaw()`).
- **I mostri spariscono in Pacifica** (`Monster.shouldDespawnInPeaceful`): un boss che estende `Monster` evocato in Pacifica viene tolto subito. Controlla `level.getDifficulty() == Difficulty.PEACEFUL` prima di evocarlo e dillo ai giocatori.
- **Oggetto da indossare in testa con una texture sua**: componente `DataComponents.EQUIPPABLE` con `Equippable.builder(EquipmentSlot.HEAD).setAsset(ResourceKey.create(EquipmentAssets.ROOT_ID, id)).setEquipSound(SoundEvents.ARMOR_EQUIP_LEATHER).setDamageOnHurt(false).build()`, il file `assets/<mod>/equipment/<nome>.json` (`{"layers": {"humanoid": [{"texture": "<mod>:<nome>"}]}}`) e la texture 64×32 con lo schema delle armature in `assets/<mod>/textures/entity/equipment/humanoid/<nome>.png` (la faccia davanti della testa è il riquadro 8..16 × 8..16). Esempio: la Maschera del Burattinaio (ModItems.java).
- **Righe sotto il nome di un oggetto**: `ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> lines.add(...))` (client, `net.fabricmc.fabric.api.client.item.v1`).
- **Un effetto che ne copia un altro** (destino *Gemelli*): mixin RETURN su `LivingEntity.addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z` quando restituisce `true`, con un flag per non ricopiarlo all'infinito (Twins.java).
- **Billboard** (un'immagine sempre rivolta alla telecamera): nel `submit` dell'entità `poseStack.rotate(camera.orientation)` (il `CameraRenderState`), come `DragonFireballRenderer`; in 26.3 le rotazioni di `PoseStack` si fanno con `rotate(Quaternionf)`, non `mulPose` (FallingHeartRenderer.java).

## 12c. Simple Voice Chat, mondo con strutture pianificate, limiti del giocatore (Quattro Limiti)
- **Simple Voice Chat facoltativa**: nel `build.gradle` il maven `https://maven.maxhenkel.de/repository/public` e `compileOnly "de.maxhenkel.voicechat:voicechat-api:2.6.27"`; nel `fabric.mod.json` l'entrypoint `"voicechat": ["com.limiti.voice.LimitiVoicePlugin"]` e `"suggests": {"voicechat": "*"}`: senza la mod la classe del plugin non viene mai caricata. Il plugin (`VoicechatPlugin.registerEvents`) annulla `MicrophonePacketEvent` di chi non deve parlare e `EntitySoundPacketEvent`/`LocationalSoundPacketEvent`/`StaticSoundPacketEvent` verso chi non deve sentire (sul server); sul client `ClientReceiveSoundEvent.EntitySound` dice chi sta parlando. La voce gira su un thread suo: legge insiemi di UUID concorrenti aggiornati dal server (`VoiceGate`), non i giocatori. Le classi che toccano l'API stanno in un pacchetto a parte e il resto del codice passa da campi statici (`Sided`), così la mod va anche senza la voce (provato con e senza, la voce carica il plugin anche nel banco di prova: "Simple Voice Chat found"). Jar per le prove: `voicechat-fabric-2.6.27+26.3.jar` da Modrinth.
- **Un tipo di mondo con strutture messe dove servono** (`world/Challenge`): world preset nel tag `minecraft:worldgen/world_preset/normal` con noise settings proprie (copia di quelle dell'overworld: stesso terreno, ma si riconosce il mondo dal generatore). Alla prima partenza (`ServerLifecycleEvents.SERVER_STARTED`) si cercano le strutture vere (`findNearestMapStructure`, `getChunk(..., ChunkStatus.STRUCTURE_STARTS)` per leggere i pezzi del villaggio senza generare i chunk), poi si **pianificano** fortezza e roccaforte: un mixin HEAD su `ChunkGenerator.createStructures` mette la struttura voluta nel suo chunk (`Structure.generate` + `StructureManager.setStartForStructure`) e uno su `tryGenerateStructure` sopprime le altre lì intorno. Va fatto **prima** che i chunk vicini siano generati del tutto, e `/locate` non le trova (cerca solo dove le metterebbe vanilla): agli occhi di ender serve un mixin su `EnderEyeItem.use` (`findNearestMapStructure`). Il contenuto di una struttura si cambia con un mixin sul `RandomSource` del pezzo (`PortalRoomMixin`: occhi fissi nelle cornici) o rimettendo blocchi e loot table dopo (sul `ChestBlockEntity`: `setLootTable(chiave)` e `setLootTableSeed(...)`; il baule si riempie quando qualcuno lo apre). Drop garantiti: `LootTableEvents.MODIFY_DROPS` sulla chiave `entities/blaze`.
- **`getHeight` su un chunk non generato** restituisce il fondo del mondo (-64): genera prima il chunk (`level.getChunk(x, z)`). Il punto di nascita in 26.3 (`LevelData.RespawnData.of(dim, pos, yaw, pitch)`) viene poi corretto da `PlayerSpawnFinder`, che cerca un posto libero entro il raggio di rinascita: per questo i giocatori nascevano bene anche con y -64.
- **I callback di Fabric (`UseBlockCallback`, `UseItemCallback`, `AttackBlockCallback`, `UseEntityCallback`) girano prima sul client**: se il client risponde `FAIL` il clic non arriva mai al server. Un messaggio "non puoi" va mostrato sul lato che rifiuta (`player.sendOverlayMessage` esiste anche nel `Player` comune), con un limite di frequenza separato per i due lati.
- **Attachment e rinascita**: Fabric copia gli attachment `copyOnDeath` nel **suo** listener di `ServerPlayerEvents.AFTER_RESPAWN` (registrato da `fabric-data-attachment-api-v1`), e l'ordine dei listener non è garantito: nel tuo `AFTER_RESPAWN` il giocatore nuovo può non avere ancora i dati. Leggili dal vecchio (`oldPlayer`): il bastone del cieco di Quattro Limiti non tornava dopo la morte per questo.
- **Contorno luminoso solo per un giocatore** (eco del cieco, creatura indicata): mixin RETURN su `Minecraft.shouldEntityAppearGlowing(Entity)`; senza squadra il contorno è bianco. Si vede attraverso i muri.
- **Sentire i suoni sul client**: mixin HEAD su `SoundEngine.play(Lnet/minecraft/client/resources/sounds/SoundInstance;)Lnet/minecraft/client/sounds/SoundEngine$PlayResult;` (cancellabile: il sordo), con `getX/Y/Z` del suono. I passi degli altri giocatori arrivano dal server circa ogni 1,7 blocchi camminati, quindi anche quelli passano da lì.
- **Nebbia**: mixin RETURN su `FogRenderer.setupFog` e cambia `fog.environmentalStart/End` e `renderDistanceStart/End` (Disabilità e Quattro Limiti); il cielo si toglie dalla camera (`Camera.extractRenderState` TAIL). Il nero totale a 2 blocchi è troppo: si vede solo nero; 4,5 blocchi con la nebbia che comincia a un quinto mostrano i piedi e chi ti sta davanti.

## 12d. Strutture da mettere con `/place structure` (Naufraghi 2.0.1)
- **Una struttura che esiste solo per il comando**: un `StructureType` suo (`Registry.register(BuiltInRegistries.STRUCTURE_TYPE, id, () -> CODEC)`, codec con `settingsCodec(i)` più i campi propri), un tipo di pezzo (`Registry.register(BuiltInRegistries.STRUCTURE_PIECE, id, (StructurePieceType.ContextlessType) Piece::new)`, il pezzo salva i suoi campi in `addAdditionalSaveData` e li rilegge nel costruttore dal `CompoundTag`) e un file `data/<mod>/worldgen/structure/<nome>.json` con `"type": "<mod>:<tipo>"`, `"biomes": []`, `"spawn_overrides": {}`, `"step": "surface_structures"`. **Senza un `structure_set`** il mondo non la genera mai, ma `/place structure <mod>:<nome>` la mostra con Tab e la mette (`world/PlacedStructure.java`).
- **Il comando dà solo il chunk**: `PlaceCommand.placeStructure` chiama `structure.generate(..., ChunkPos.containing(pos), 0, level, b -> true)` e la posizione esatta si perde. Per averla (e per sapere chi l'ha chiesta) un `@WrapMethod(method = "placeStructure")` di MixinExtras su `PlaceCommand` tiene la richiesta in un `ThreadLocal` per tutta la chiamata (`mixin/PlaceCommandMixin`); `findGenerationPoint` senza richiesta restituisce `Optional.empty()`, così niente altro può farla partire. Nel `GenerationContext` del comando `heightAccessor()` è il `ServerLevel`.
- Se `findGenerationPoint` è vuoto il comando dice solo "Piazzamento della struttura non riuscito": il motivo va detto prima con `source.sendFailure(...)` (rosso, come gli errori del comando).
- Il comando controlla che il riquadro della struttura sia in chunk caricati (`checkLoaded`) e chiama `postProcess` di ogni pezzo una volta per ogni chunk che il pezzo tocca: con un pezzo di un blocco solo (`new BoundingBox(pos)`) `postProcess` viene chiamato una volta, e lì il `WorldGenLevel` è il `ServerLevel` stesso, quindi si può costruire con il codice che la mod ha già (`setBlock` anche fuori dal chunk, o lavoro sparso nei tick dopo come le isole).
- La struttura non viene salvata: `/locate` non la trova e il mondo non se ne ricorda. Quello che serve (dov'è, a che punto è) va in un `SavedData` della mod.

## 12e. Particelle grandi, laser, cannocchiale, luna (Minecraft Letale)
- **Vanilla scarta una particella quando il suo centro esce dallo schermo**: `QuadParticleGroup.extractRenderState` chiama `Frustum.pointInFrustum(x, y, z)` per ogni `SingleQuadParticle`. Con nuvolette larghe blocchi (fungo atomico, gas) i bordi spariscono di colpo quando il centro esce. Un `@WrapOperation` di MixinExtras su quella chiamata, con `@Local SingleQuadParticle particle`, per le proprie particelle grandi usa `frustum.isVisible(new AABB(...))` con il raggio della particella (`client/mixin/QuadParticleGroupMixin.java`).
- **Una nuvola fatta di particelle deve muoverle lei**: particelle lasciate dove nascono disegnano la strada fatta (un fungo diventava un cono rovesciato). Particelle "gestite" con vita infinita e senza velocità (`LetaleParticle.managed()`), spostate ogni tick con `place(x, y, z, size, alpha, r, g, b, glow)` da `ClientTickEvents.END_CLIENT_TICK` (dopo il tick delle particelle, così l'interpolazione con `xo/yo/zo` resta liscia), e tolte con `remove()` quando la nuvola finisce (`client/fx/MushroomCloud.java`).
- **`AreaEffectCloud.clientTick` crea ceil(π r²) particelle a tick** (39 per un raggio di 3,5): con una particella grande e che cresce, da dentro sono quadrati enormi. Il provider ne tiene una su qualche (`random.nextInt(5) != 0` → `null`), piccole e con texture morbide 16×16.
- **Laser e raggi**: `RenderTypes.lightning()` somma i colori, quindi su un cielo chiaro un raggio rosso diventa bianco o sparisce; `RenderTypes.debugQuads()` (POSITION_COLOR, mescolato con l'alfa, senza culling) va bene, con un alone largo e trasparente sotto un nucleo stretto. Da lontano un nastro sottile è meno di un pixel: la larghezza minima cresce con la distanza dalla telecamera (`max(larghezza, distanza × 0,0035)`, circa due pixel). Si disegna in `LevelRenderEvents.COLLECT_SUBMITS` con `context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, buffer) -> ...)` (`client/fx/Lasers.java`).
- **Mirino tipo cannocchiale per un oggetto proprio**: mixin RETURN su `Player.isScoping()` (zoom e braccio come il cannocchiale) e, dato che la texture vanilla in 26.3 è una finestra quadrata di legno, un `@Inject` HEAD cancellabile su `Hud.extractSpyglassOverlay(Lnet/minecraft/client/gui/GuiGraphicsExtractor;F)V` che disegna la propria (`client/mixin/HudMixin.java`, `gui/rifle_scope.png`).
- **Luna diversa** (luna di sangue): mixin su `SkyRenderer.renderMoon`: `@ModifyVariable` HEAD sulla `MoonPhase` (piena), `@ModifyArg` indice 2 su `applyCelestialBodyTransform(PoseStack, F, F)` (la scala) e indice 1 su `DynamicGpuData.writeTransform(Matrix4f, Vector4f)` (il colore) (`client/mixin/SkyRendererMixin.java`).
- **Il tipo di mondo del server di prova** va scritto nel `server.properties` prima che il mondo nasca: `level-type=<mod>\:<preset>` (con i due punti protetti).
- **Quanto si muove un giocatore, sul server** (Letale 1.1.0): a fine tick (`ServerTickEvents.END_SERVER_TICK`) `xo/yo/zo` di un `ServerPlayer` sono già la posizione attuale (`ServerGamePacketListenerImpl.tickPlayer` li mette dopo il tick dei mondi, e i pacchetti di movimento arrivano tra un tick e l'altro), quindi `getX() - xo` lì vale sempre 0: tieni la posizione del tick prima in un tuo campo. Per "si sta muovendo?" usa `getKnownMovement()` (il movimento dell'ultimo pacchetto), non `getDeltaMovement()`.
- **Le cadute di un giocatore, sul server**: un client lento manda una caduta intera tra due tick, quindi `onGround()` e `fallDistance` letti a fine tick non dicono quanto è caduto (nella prova una caduta di 3 blocchi dava 0 o 0,8, e accovacciarsi sembrava una caduta di 1,6). Il punto giusto è `LivingEntity.causeFallDamage(DFLnet/minecraft/world/damagesource/DamageSource;)Z` (mixin HEAD, `damageModifier > 0`): gira mentre si leggono i pacchetti, con la distanza vera.
- **Un oggetto equipaggiabile in testa senza asset di equipaggiamento** (`Equippable` con `setAsset` assente) viene disegnato da vanilla sopra la testa come oggetto (`CustomHeadLayer`, perché `HumanoidArmorLayer.shouldRender` è falso). Se lo disegni tu, dagli un asset (`equipment/<nome>.json`) con un livello trasparente.

## 12f. Boss, villaggi e cupole (Tsunami Elementali)
- **I golem di ferro attaccano i mostri anche in Pacifica**: `TargetingConditions.test` guarda la difficoltà solo quando non c'è chi cerca (`targeter == null`); quando cerca un mob vale `Mob.canAttack`, che in Pacifica rifiuta solo i giocatori. Un boss passato vicino a un villaggio veniva ucciso dal golem in mezzo minuto (nelle prove sembrava che morisse da solo). Se un boss deve essere combattuto dai giocatori, dai poco danno alle creature che non sono giocatori (`source.getEntity() instanceof LivingEntity && !(... instanceof Player)`).
- **Per sapere chi ferisce un mostro** in una prova: una riga di log in `hurtServer` (da chi, `source.getMsgId()`, quanto, vita rimasta) accesa da un file nella cartella del server, e `/damage <bersaglio> <quanto> <tipo> by <entità>` per provare ogni strada (es. `minecraft:mob_attack by @e[type=minecraft:iron_golem,limit=1]`, `minecraft:player_attack by Mario`, `minecraft:arrow by Mario`).
- **Geometria che deve restare fuori da una cupola di vetro** (un'onda, un'inondazione): controllare solo i vertici non basta, un quadrilatero grande attraversa la sfera con tutti i vertici fuori. Serve il controllo triangolo-sfera (vertici, lati, faccia) e, per le superfici piatte vicino alla cupola, pezzi piccoli (2 blocchi) perché il taglio segua la curva.

## 12g. Persone che camminano in costruzioni grandi (Prigioni)
- **`BlockBehaviour.isPathfindable(BlockState, PathComputationType)` di default è `!isCollisionShapeFullBlock`** (per LAND e AIR): ogni blocco della mod che non è un cubo pieno (pali, piedistalli, mobili) sembra attraversabile al pathfinder, e chi ci cammina contro resta lì a spingere. Va sovrascritto (`protected boolean isPathfindable(...)`): `false` per quello che non si attraversa, oppure guardare la collisione (`state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)`, passabile se è vuota o alta al massimo 0,25 con `max(Direction.Axis.Y)`). Gli scalini (`StairBlock`) non sono "pathfindable": i mob ci salgono con i nodi di salto (altezza `max(1.125, maxUpStep)`).
- **Quanti nodi guarda il pathfinder**: `FOLLOW_RANGE` × 16 (con 64 sono 1024); per costruzioni grandi `PathNavigation.setMaxVisitedNodesMultiplier(3.0F)`. Un percorso che non arriva finisce nel nodo più vicino al bersaglio (`Path.canReach()` falso, `getEndNode().asBlockPos()`): spesso su un altro piano, raggiunto da un'altra scala. Per capire dove vanno: una riga di log per ogni percorso nuovo (posizione, bersaglio, nodi, fine, `reaches`/`partial`), solo quando cambia.
- **`ServerPlayer.hurtServer` controlla il PvP prima di `ServerLivingEntityEvents.ALLOW_DAMAGE`**: un'arma che deve fare qualcosa a un giocatore anche con il PvP spento (stordire, ammanettare) passa da `AttackEntityCallback` (sul server ogni risultato diverso da PASS annulla l'attacco di vanilla).
- **Danni che non devono uccidere** (personaggi per un video): in `hurtServer`, se `damage >= getHealth()` e la fonte non ha il tag `DamageTypeTags.BYPASSES_INVULNERABILITY` (`/kill`, il vuoto), metti la vita a 1, stordisci e rispondi `false`.
- Le skin vere dei giocatori: `https://api.mojang.com/users/profiles/minecraft/<nome>` (uuid) → `https://sessionserver.mojang.com/session/minecraft/profile/<uuid>` (proprietà `textures` in base64, con `SKIN.url` e `metadata.model` = `slim` per le braccia sottili).

## 12h. Una casa sott'acqua: liquidi, luce, creature dalle braccia lunghe (Ondate 1.1.0)
- **Non disegnare un liquido** (il mare intorno a una casa di vetro era un velo scuro su ogni finestra): in 26.3 vanilla passa da `FluidRenderer.tesselate(BlockAndTintGetter, BlockPos, Output, BlockState, FluidState)`; `FluidRendering.render(...)` di Fabric viene chiamato solo per i liquidi con un gestore registrato, mentre Sodium 0.9 ci passa sempre: servono tutti e due i mixin (`mods/ondate/src/client/java/com/ondate/client/mixin/FluidRendererMixin.java` e `FluidRenderingMixin.java`).
- **Buio vero**, qualunque sia la luminosità scelta dal giocatore: mixin TAIL su `LightmapRenderStateExtractor.extract` (`ambientColor`, `skyFactor`, `brightness` di `LightmapRenderState`; solo con `needsUpdate`). Per illuminare di più un mob qualsiasi, anche di un'altra mod: mixin RETURN su `EntityRenderer.getPackedLightCoords(Entity, float)` e `LightCoordsUtil.withBlock(...)`. La luminosità cala in fretta: 15 = 1, 13 = 0,6, 10 = 0,33, 8 = 0,22.
- **Spostare una costruzione in una dimensione di acqua** senza far cadere e scorrere niente: blocchi messi con `UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE | UPDATE_SUPPRESS_DROPS | UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS` (`Hull.QUIET`) e un mixin su `FlowingFluid.tick` che ferma l'acqua di vanilla in quella dimensione.
- **Un comando `tp` scritto dalla console** porta il giocatore nell'Overworld, da qualsiasi dimensione: per restare dov'è, `execute in <dimensione> run tp ...`.
- **Creature con braccia lunghe vicino a un vetro** (un calamaro): sommare un colpo alle animazioni di fermo e di nuoto porta le braccia oltre il vetro. Un'animazione `once` prende il posto dei loop (peso dei loop × (1 − dissolvenza)); la posa "abbracciato" segue la **distanza** dal vetro e non il tempo (il server sincronizza quale finestra e che lato, il client misura); l'ultimo tratto della rincorsa è una linea retta che arriva esattamente al tick del colpo; per andarsene indietreggia guardando il vetro. Il punto dove fermarsi viene dal modello (il piano davanti al muso), non dal riquadro: quello dei mob di altre mod spesso è più corto del muso.
- **Chi muore a partita finita**: `ServerPlayerEvents.AFTER_RESPAWN` arriva anche minuti dopo, quando la partita non c'è più; se va riportato con gli altri, va ricordato chi era ancora sulla schermata di morte (`!p.isAlive()`) quando tutti gli altri sono stati spostati.
- **Titoli sull'HUD e schermata di morte**: l'HUD si disegna anche sotto `DeathScreen`: un titolo grande ci finisce sopra. Se la schermata è aperta non si disegna.

## 12i. Vietare le azioni a un giocatore (Vincoli, Elementi)
- **Tutto da un punto solo** (`mods/vincoli/src/main/java/com/vincoli/rule/Gates.java`), con le stesse regole sui due lati così non sfarfalla niente: `AttackBlockCallback` e `PlayerBlockBreakEvents.BEFORE` (rompere), `UseBlockCallback` (aprire, e piazzare: la risposta dipende da cosa c'è in mano e dal blocco), `UseItemCallback` (secchi, perle, archi), `AttackEntityCallback` e `UseEntityCallback`. Le callback non bastano per: piazzare davvero (`BlockItem.place` HEAD, anche per i blocchi messi da altre strade), la griglia 2×2 e il risultato del banco (`AbstractContainerMenu.clicked` HEAD, con `ResultSlot`), togliere un'arma tenuta premuta.
- Asce, zappe e pale in 26.3 sono oggetti normali con il componente `BLOCK_TRANSFORMER`: per sapere se un clic destro cambierebbe il blocco si guardano le sue `transforms()`.
- Un'azione fermata sul client va comunque raccontata al server (`Net.Tried`, al massimo una volta al secondo), se no i conteggi restano a zero.
- **Cambiare misura a un giocatore** (`Attributes.SCALE`): un po' per tick e solo se il riquadro nuovo ci sta (`level.noCollision(player, box)`), se no soffoca nel soffitto; chi torna grande dentro un buco aspetta di uscirne.
- **Una texture grigia tinta con il colore della pelle** (`client/render/SkinTone`, il colore più comune della parte bassa del viso letto dalla skin) dà braccia e gambe nude giuste per ogni skin.

## 12j. Un posto finto che si muove, folla mossa dal codice (Ultimo Ascensore)

- **Un ascensore che non si muove**: la stanza sta ferma in una dimensione sua; quando le porte sono chiuse il client disegna davanti ai vetri un muro che scorre (`submitCustomGeometry`) e intanto il server ridipinge i blocchi dietro, poche fette a tick (`UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE | UPDATE_SUPPRESS_DROPS | UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS`: niente vicini che reagiscono, niente cose che cadono). Il momento in cui cambiare i blocchi e togliere i personaggi è quando il muro copre **tutta** l'apertura, non quando le porte si chiudono: dai vetri si vede.
- **Stessa luce per tutti, qualunque luminosità abbiano scelto**: TAIL su `LightmapRenderStateExtractor.extract` (`ambientColor`, `skyFactor = 0`, `blockFactor`, `brightness`), e RETURN su `FogRenderer.setupFog` (tutti i campi `*Start`/`*End` di `FogData` e `color`) per il buio in fondo a un corridoio.
- **Personaggi che seguono un copione**: un'entità senza IA con posizione decisa dal server a ogni tick (`setPos` + `setYRot`) e un'«azione» sincronizzata con il suo istante d'inizio; ogni client anima da lì, e le animazioni restano uguali per tutti anche con il lag. Il colore della pelle o la skin di un giocatore si passa per nome (`player:<uuid>`) e il client la cerca in `PlayerInfo`.
- **Non farli passare dentro i giocatori**: una spinta di lato rispetto alla direzione di marcia, più forte da vicino, e il lato scelto dal segno del prodotto vettoriale (così non oscilla); in più `EntityRenderer.shouldRender(entity, frustum, x, y, z, partial)` falso quando gli occhi sono dentro il corpo.
- **Clic ripetuti**: ogni clic è un `useItemOn` a sé (niente pausa di 4 tick: quella vale solo tenendo premuto, 5 al secondo). Con un client lento più clic arrivano al server nello stesso istante: se i clic contano (tiro alla fune con una leva) il limite per giocatore va in tick del server, e i numeri vanno tarati perché basti tenere premuto.
- **Un errore in un tick del server ferma tutto il server** (e una registrazione): se una mod gira tutta da un suo `END_SERVER_TICK`, mettere un try/catch intorno al tick della partita, scrivere l'errore una volta e andare avanti senza la cosa che l'ha dato.

## 13. Cose non ancora usate nel repository (verifica nei sorgenti)

Queste non ci sono in nessuna mod 26.3: prima di scriverle, cerca la firma vera nei sorgenti decompilati (`grep -rn "nome" <sorgenti>/common/net/minecraft/...`) e prendi come modello una classe vanilla simile.
- **Uso tenuto premuto** (archi, tridente, cariche): `Item.use` → `player.startUsingItem(hand)`, `getUseDuration`, `getUseAnimation` (`ItemUseAnimation`), `onUseTick`, `releaseUsing`; guarda `BowItem` e `TridentItem`. Lo yo-yo (Forge) evitava `startUsingItem` perché rallenta il giocatore.
- **Armi e attrezzi**: `Item.Properties` con i componenti di arma/attrezzo e i modificatori di attributo; modello item con parent `minecraft:item/handheld`; guarda come vanilla registra le spade in `Items`.
- **Proiettili**: `Filo Rosso` ha `entity/Missile` (ThrowableProjectile senza gravità) e `MissileRenderer`; per la mira guarda `Projectile.shootFromRotation`, per un dato sincronizzato `SynchedEntityData.defineId` + `onSyncedDataUpdated`, per una dimensione che cambia `getDimensions` + `refreshDimensions()`.
- **Esplosioni**: `ServerLevel.explode(...)` con `ExplosionDamageCalculator` e `Level.ExplosionInteraction` (rispetta `minecraft:mob_griefing`); il danno vanilla delle esplosioni scala con la difficoltà: se il danno è un requisito, fallo tu con un tipo di danno `scaling: never` e usa l'esplosione solo per effetto e blocchi.
- **Suoni in loop sul client**: `AbstractTickableSoundInstance`; in 26.3 non c'è ancora, l'unico esempio è `YoyoSpinSound` dello yo-yo (Forge 1.20.1, `mods/rainbow-yoyo/src/main/java/com/rainbowyoyo/client/sound/`): controlla la firma nei sorgenti 26.3.
