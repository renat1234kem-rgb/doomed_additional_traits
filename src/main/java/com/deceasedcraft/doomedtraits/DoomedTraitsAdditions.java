package com.deceasedcraft.doomedtraits;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

@Mod(DoomedTraitsAdditions.MOD_ID)
public class DoomedTraitsAdditions {
    public static final String MOD_ID = "doomed_traits_additions";
    public static final Logger LOGGER = LogUtils.getLogger();

    public DoomedTraitsAdditions() {
        LOGGER.info("Doomed Traits Additions loaded");
    }
}
