#!/usr/bin/env python3
"""Verify required client mixin refmap selectors against intermediary MC bytecode."""
import json
import re
import struct
import sys
import zipfile
from contextlib import ExitStack
from pathlib import Path

REQUIRED = {
    "de/teamlapen/vampirism/mixin/client/LocalPlayerCoffinSleepMixin": [
        "tick()V",
        "Lnet/minecraft/client/player/AbstractClientPlayer;tick()V",
    ],
    "de/teamlapen/vampirism/mixin/client/LivingEntityRendererMixin": [
        "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        "setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V",
    ],
    "de/teamlapen/vampirism/mixin/client/CameraCoffinSleepMixin": [
        "setup(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V",
    ],
    "de/teamlapen/vampirism/mixin/client/ClientRecipeBookWeaponTableMixin": [
        "getCategory(Lnet/minecraft/world/item/crafting/Recipe;)Lnet/minecraft/client/RecipeBookCategories;",
    ],
    "de/teamlapen/vampirism/mixin/client/ClientPacketListenerEntitySyncMixin": [
        "handleAddEntity(Lnet/minecraft/network/protocol/game/ClientboundAddEntityPacket;)V",
    ],
    "de/teamlapen/vampirism/mixin/client/MotherBossMusicMixin": [
        "getSituationalMusic()Lnet/minecraft/sounds/Music;",
    ],
    "de/teamlapen/vampirism/mixin/BrewingStandPotionSlotMixin": [
        "mayPlaceItem(Lnet/minecraft/world/item/ItemStack;)Z",
    ],
    "de/teamlapen/vampirism/mixin/BrewingStandMenuQuickMoveMixin": [
        # The @Inject annotation declares a bare source method selector. Its refmap
        # value still carries and is resolved against the exact intermediary descriptor.
        "quickMoveStack",
    ],
    "de/teamlapen/vampirism/mixin/MerchantBloodBottleTransferMixin": [
        "clicked",
    ],
    "de/teamlapen/vampirism/mixin/MerchantMenuBloodBottleQuickMoveMixin": [
        "quickMoveStack",
    ],
    "de/teamlapen/vampirism/mixin/MixinPlayerEntity": [
        "getProjectile",
        "Lnet/minecraft/world/item/ProjectileWeaponItem;getSupportedHeldProjectiles()Ljava/util/function/Predicate;",
        "Lnet/minecraft/world/item/ProjectileWeaponItem;getAllSupportedProjectiles()Ljava/util/function/Predicate;",
    ],
    "de/teamlapen/vampirism/mixin/MinionRemovalDiagnosticsMixin": [
        "setRemoved(Lnet/minecraft/world/entity/Entity$RemovalReason;)V",
    ],
    "de/teamlapen/vampirism/mixin/RefinementEnchantmentMixin": [
        "canEnchant(Lnet/minecraft/world/item/ItemStack;)Z",
    ],
    "de/teamlapen/vampirism/mixin/RefinementRepairItemRecipeMixin": [
        "matches(Lnet/minecraft/world/inventory/CraftingContainer;Lnet/minecraft/world/level/Level;)Z",
        "assemble(Lnet/minecraft/world/inventory/CraftingContainer;Lnet/minecraft/core/RegistryAccess;)Lnet/minecraft/world/item/ItemStack;",
    ],
    "de/teamlapen/vampirism/mixin/RefinementGrindstoneMenuMixin": [
        "createResult()V",
    ],
    "de/teamlapen/vampirism/mixin/LivingEntityEvasionOilMixin": [
        "actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V",
    ],
    "de/teamlapen/vampirism/mixin/MobSpawnSurfaceMixin": [
        "finalizeSpawn(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/world/DifficultyInstance;Lnet/minecraft/world/entity/MobSpawnType;Lnet/minecraft/world/entity/SpawnGroupData;Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/world/entity/SpawnGroupData;",
    ],
    "de/teamlapen/vampirism/mixin/ServerLevelSpawnSurfaceMixin": [
        "addEntity(Lnet/minecraft/world/entity/Entity;)Z",
    ],
    "de/teamlapen/vampirism/mixin/ServerEntityStartTrackingMixin": [
        "sendPairingData(Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V",
    ],
    "de/teamlapen/vampirism/mixin/WorldGenRegionSpawnSurfaceMixin": [
        "addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z",
    ],
}

EXPECTED_CONFIGS = {
    "de/teamlapen/vampirism/mixin/client/LocalPlayerCoffinSleepMixin": "vampirism_port_client.mixins.json",
    "de/teamlapen/vampirism/mixin/client/LivingEntityRendererMixin": "vampirism_port_client.mixins.json",
    "de/teamlapen/vampirism/mixin/client/CameraCoffinSleepMixin": "vampirism_port_camera.mixins.json",
    "de/teamlapen/vampirism/mixin/client/ClientRecipeBookWeaponTableMixin": "vampirism_port_recipebook.mixins.json",
    "de/teamlapen/vampirism/mixin/client/ClientPacketListenerEntitySyncMixin": "vampirism_port_client.mixins.json",
    "de/teamlapen/vampirism/mixin/client/MotherBossMusicMixin": "vampirism_port_client.mixins.json",
    "de/teamlapen/vampirism/mixin/BrewingStandPotionSlotMixin": "vampirism_port.mixins.json",
    "de/teamlapen/vampirism/mixin/BrewingStandMenuQuickMoveMixin": "vampirism_port.mixins.json",
    "de/teamlapen/vampirism/mixin/MerchantBloodBottleTransferMixin": "vampirism_port.mixins.json",
    "de/teamlapen/vampirism/mixin/MerchantMenuBloodBottleQuickMoveMixin": "vampirism_port.mixins.json",
    "de/teamlapen/vampirism/mixin/MixinPlayerEntity": "vampirism_port.mixins.json",
    "de/teamlapen/vampirism/mixin/MinionRemovalDiagnosticsMixin": "vampirism_port.mixins.json",
    "de/teamlapen/vampirism/mixin/RefinementEnchantmentMixin": "vampirism_port.mixins.json",
    "de/teamlapen/vampirism/mixin/RefinementRepairItemRecipeMixin": "vampirism_port.mixins.json",
    "de/teamlapen/vampirism/mixin/RefinementGrindstoneMenuMixin": "vampirism_port.mixins.json",
    "de/teamlapen/vampirism/mixin/LivingEntityEvasionOilMixin": "vampirism_port.mixins.json",
    "de/teamlapen/vampirism/mixin/MobSpawnSurfaceMixin": "vampirism_port.mixins.json",
    "de/teamlapen/vampirism/mixin/ServerLevelSpawnSurfaceMixin": "vampirism_port.mixins.json",
    "de/teamlapen/vampirism/mixin/ServerEntityStartTrackingMixin": "vampirism_port.mixins.json",
    "de/teamlapen/vampirism/mixin/WorldGenRegionSpawnSurfaceMixin": "vampirism_port.mixins.json",
}

# @Shadow references are remapped in the mixin bytecode rather than emitted as
# @Inject selector entries in the refmap. Verify their exact intermediary target.
SHADOW_TARGETS = {
    "de/teamlapen/vampirism/mixin/MerchantMenuBloodBottleQuickMoveMixin": [
        ("net/minecraft/class_1728", "method_20595", "()V"),  # MerchantMenu.playTradeSound
    ],
}

ENUM_EXTENSION_MIXIN = "de/teamlapen/vampirism/mixin/MobCategoryExtensionMixin"
ENUM_EXTENSION_CONFIG = "vampirism_port.mixins.json"
ENUM_EXTENSION_TARGET = "net/minecraft/class_1311"
ENUM_EXTENSION_CONSTRUCTOR = "(Ljava/lang/String;ILjava/lang/String;IZZI)V"
ENUM_EXTENSION_TARGET_DESCRIPTOR = f"L{ENUM_EXTENSION_TARGET};"
ENUM_EXTENSION_SYMBOLS = {
    "VAMPIRISM_PORT_HUNTER",
    "vampirism_hunter",
    "VAMPIRISM_PORT_VAMPIRE",
    "vampirism_vampire",
    ENUM_EXTENSION_TARGET_DESCRIPTOR,
    ENUM_EXTENSION_CONSTRUCTOR,
}

JEI_BREWING_SYMBOLS = {
    "createHolyWaterBrewingRecipes",
    "createBrewingRecipe",
    "pure_salt_water_brewing",
    # javac stores the dynamic recipe ID as a StringConcatFactory template.
    "holy_water_splash_\u0001",
    "normal",
    "enhanced",
    "ultimate",
    "PURE_SALT",
    "PURE_SALT_WATER",
    # The remapped 1.20.1 intermediary JAR names this field field_8054.
    "field_8054",
    "HOLY_WATER_BOTTLE_NORMAL",
    "HOLY_WATER_BOTTLE_ENHANCED",
    "HOLY_WATER_BOTTLE_ULTIMATE",
    "HOLY_WATER_SPLASH_BOTTLE_NORMAL",
    "HOLY_WATER_SPLASH_BOTTLE_ENHANCED",
    "HOLY_WATER_SPLASH_BOTTLE_ULTIMATE",
}

def u1(data, off): return data[off], off+1
def u2(data, off): return struct.unpack_from('>H',data,off)[0], off+2
def u4(data, off): return struct.unpack_from('>I',data,off)[0], off+4

def class_methods(data):
    if data[:4] != b'\xca\xfe\xba\xbe': raise ValueError('invalid class file')
    off=8; count,off=u2(data,off); cp=[None]*count; i=1
    while i<count:
        tag,off=u1(data,off)
        if tag==1:
            n,off=u2(data,off); cp[i]=data[off:off+n].decode('utf-8','replace'); off+=n
        elif tag in (3,4): off+=4
        elif tag in (5,6): off+=8; i+=1
        elif tag in (7,8,16,19,20): off+=2
        elif tag in (9,10,11,12,17,18): off+=4
        elif tag==15: off+=3
        else: raise ValueError(f'unknown constant-pool tag {tag}')
        i+=1
    off+=6
    interfaces,off=u2(data,off); off+=2*interfaces
    fields,off=u2(data,off)
    def skip_members(n,off):
        for _ in range(n):
            off+=6; ac,off=u2(data,off)
            for _ in range(ac):
                _,off=u2(data,off); ln,off=u4(data,off); off+=ln
        return off
    off=skip_members(fields,off)
    methods,off=u2(data,off); found=set()
    for _ in range(methods):
        off+=2; ni,off=u2(data,off); di,off=u2(data,off); found.add((cp[ni],cp[di]))
        ac,off=u2(data,off)
        for _ in range(ac):
            _,off=u2(data,off); ln,off=u4(data,off); off+=ln
    return found

def class_utf8_constants(data):
    if data[:4] != b'\xca\xfe\xba\xbe': raise ValueError('invalid class file')
    off=8; count,off=u2(data,off); values=set(); i=1
    while i<count:
        tag,off=u1(data,off)
        if tag==1:
            n,off=u2(data,off); values.add(data[off:off+n].decode('utf-8','replace')); off+=n
        elif tag in (3,4): off+=4
        elif tag in (5,6): off+=8; i+=1
        elif tag in (7,8,16,19,20): off+=2
        elif tag in (9,10,11,12,17,18): off+=4
        elif tag==15: off+=3
        else: raise ValueError(f'unknown constant-pool tag {tag}')
        i+=1
    return values

def parse_target(value):
    m=re.fullmatch(r'L([^;]+);([^ (]+)(\(.*)',value)
    if not m: raise ValueError('invalid refmap target: '+value)
    return m.group(1),m.group(2),m.group(3)

def main():
    structural_only = len(sys.argv) == 3 and sys.argv[1] == '--structural-only'
    if structural_only:
        jar_path = Path(sys.argv[2])
        mc_path = None
    elif len(sys.argv) == 3:
        jar_path, mc_path = map(Path, sys.argv[1:])
    else:
        raise SystemExit('usage: verify_client_mixin_artifact.py [--structural-only] <production.jar> [minecraft-intermediary.jar]')

    with ExitStack() as stack:
        jar = stack.enter_context(zipfile.ZipFile(jar_path))
        mc = stack.enter_context(zipfile.ZipFile(mc_path)) if mc_path is not None else None
        names=set(jar.namelist())
        mod=json.loads(jar.read('fabric.mod.json'))
        configs=mod.get('mixins',[])
        if len(configs)!=len(set(configs)): raise AssertionError('duplicate mixin config registration')
        ownership={}
        config_data={}
        for name in configs:
            cfg=json.loads(jar.read(name)); refmap_name=cfg.get('refmap')
            if not refmap_name or refmap_name not in names: raise AssertionError(f'{name}: missing declared refmap {refmap_name}')
            refmap=json.loads(jar.read(refmap_name)).get('mappings',{})
            config_data[name]=(cfg,refmap)
            for section in ('mixins','client','server'):
                for short in cfg.get(section,[]):
                    key=cfg.get('package','').replace('.','/')+'/'+short.replace('.','/')
                    ownership.setdefault(key,[]).append((name,refmap))
        for mixin,selectors in REQUIRED.items():
            owners=ownership.get(mixin,[])
            if len(owners)!=1: raise AssertionError(f'{mixin}: expected exactly one config owner, got {len(owners)}')
            cfg_name,refmap=owners[0]
            cls=mixin+'.class'
            if cls not in names: raise AssertionError('missing remapped mixin class '+cls)
            entries=refmap.get(mixin,{})
            if not entries: raise AssertionError(f'{cfg_name}: no mapping entries for {mixin}')
            for selector in selectors:
                if selector not in entries: raise AssertionError(f'{cfg_name}: refmap lacks declared selector {selector}')
                owner,name,desc=parse_target(entries[selector])
                if mc is not None:
                    class_path=owner+'.class'
                    try: bytecode=mc.read(class_path)
                    except KeyError: raise AssertionError('intermediary class absent from Minecraft JAR: '+class_path)
                    if (name,desc) not in class_methods(bytecode):
                        raise AssertionError(f'intermediary target does not resolve: {owner}.{name}{desc}')
                print(f'PASS {mixin} {selector} -> {owner}.{name}{desc} via {cfg_name}')
        for mixin in REQUIRED:
            owner=ownership[mixin][0][0]
            expected=EXPECTED_CONFIGS[mixin]
            if owner!=expected: raise AssertionError(f'{mixin}: expected {expected}, got {owner}')
        enum_owners=ownership.get(ENUM_EXTENSION_MIXIN,[])
        if len(enum_owners)!=1 or enum_owners[0][0]!=ENUM_EXTENSION_CONFIG:
            raise AssertionError(f'{ENUM_EXTENSION_MIXIN}: expected exactly one required common owner in {ENUM_EXTENSION_CONFIG}')
        enum_cfg=config_data[ENUM_EXTENSION_CONFIG][0]
        if enum_cfg.get('required') is not True or enum_cfg.get('compatibilityLevel')!='JAVA_17':
            raise AssertionError(f'{ENUM_EXTENSION_CONFIG}: enum extension must remain required and Java 17 compatible')
        if mod.get('depends',{}).get('fabricloader')!='>=0.19.0':
            raise AssertionError('fabricloader dependency must require the supported enum-extension minimum >=0.19.0')
        enum_class_path=ENUM_EXTENSION_MIXIN+'.class'
        if enum_class_path not in names:
            raise AssertionError('missing packaged enum extension mixin '+enum_class_path)
        enum_bytes=jar.read(enum_class_path)
        enum_constants=class_utf8_constants(enum_bytes)
        missing_enum_symbols=sorted(ENUM_EXTENSION_SYMBOLS-enum_constants)
        if missing_enum_symbols:
            raise AssertionError('enum extension mixin lost remapped target/constructor symbols: '+', '.join(missing_enum_symbols))
        enum_major=struct.unpack_from('>H',enum_bytes,6)[0]
        if enum_major!=61:
            raise AssertionError(f'enum extension mixin must target Java 17 bytecode (major 61), got {enum_major}')
        if mc is not None:
            try: enum_target_methods=class_methods(mc.read(ENUM_EXTENSION_TARGET+'.class'))
            except KeyError: raise AssertionError('intermediary MobCategory class absent from Minecraft JAR')
            if ('<init>',ENUM_EXTENSION_CONSTRUCTOR) not in enum_target_methods:
                raise AssertionError('intermediary MobCategory constructor does not match the enum extension descriptor')
        print(f'PASS required enum extension {ENUM_EXTENSION_MIXIN} -> {ENUM_EXTENSION_TARGET}.<init>{ENUM_EXTENSION_CONSTRUCTOR}')
        if mc is not None:
            for mixin, targets in SHADOW_TARGETS.items():
                mixin_constants=class_utf8_constants(jar.read(mixin+'.class'))
                for owner, name, desc in targets:
                    try: target_methods=class_methods(mc.read(owner+'.class'))
                    except KeyError: raise AssertionError('intermediary shadow class absent from Minecraft JAR: '+owner+'.class')
                    if (name,desc) not in target_methods:
                        raise AssertionError(f'intermediary shadow target does not resolve: {owner}.{name}{desc}')
                    if owner not in mixin_constants or name not in mixin_constants or desc not in mixin_constants:
                        raise AssertionError(f'remapped mixin shadow reference missing: {mixin} -> {owner}.{name}{desc}')
                    print(f'PASS {mixin} @Shadow -> {owner}.{name}{desc}')
        jei_plugin='de/teamlapen/vampirism/client/compat/jei/VampirismJeiPlugin.class'
        if jei_plugin not in names: raise AssertionError('missing optional JEI plugin class '+jei_plugin)
        jei_symbols=class_utf8_constants(jar.read(jei_plugin))
        missing=sorted(JEI_BREWING_SYMBOLS-jei_symbols)
        if missing: raise AssertionError('JEI brewing descriptor symbols absent from plugin artifact: '+', '.join(missing))
        print('PASS optional JEI brewing descriptor symbol contract')
    if mc is None:
        print('SKIP intermediary bytecode target resolution: Minecraft intermediary JAR is not cached')
        print('PASS common/client mixin artifact structure and refmap selectors')
    else:
        print('PASS common/client mixin artifact and intermediary targets')

if __name__=='__main__': main()
