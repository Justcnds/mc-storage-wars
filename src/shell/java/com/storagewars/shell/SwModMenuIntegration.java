package com.storagewars.shell;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

public class SwModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> {
            SwHotEngine eng = SwBridge.getEngine();
            return eng != null ? eng.createConfigScreen(parent) : null;
        };
    }
}
