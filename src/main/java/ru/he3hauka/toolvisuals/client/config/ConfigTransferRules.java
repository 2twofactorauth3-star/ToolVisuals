package ru.he3hauka.toolvisuals.client.config;

import java.util.Set;
import ru.he3hauka.toolvisuals.client.module.VisualModule;
import ru.he3hauka.toolvisuals.client.module.VisualSetting;

final class ConfigTransferRules {
    static final Set<VisualModule> PERSONAL_MODULES=Set.of(VisualModule.AUCTION_HELPER,VisualModule.KEYBINDS,VisualModule.VOICE_CHAT,VisualModule.MINI_GAMES,
            VisualModule.AUTO_WIN,VisualModule.AUTO_LOSE);
    private ConfigTransferRules(){}
    static String preset(ConfigSnapshot snapshot){
        var json=ConfigCodec.object(snapshot);
        for(var field:new String[]{"nickname","autoWinMessage","autoLoseMessage","uiLanguage","menuBindingVersion","hudEditorToolbar","hudLocks","customTitleMenu","chatSize","menuAppearance"})json.remove(field);
        var modules=json.getAsJsonArray("modules");
        for(int index=modules.size()-1;index>=0;index--){String id=modules.get(index).getAsString();if(PERSONAL_MODULES.stream().anyMatch(module->module.id.equals(id)))modules.remove(index);}
        var values=json.getAsJsonObject("values");for(var setting:VisualSetting.values())if(PERSONAL_MODULES.contains(setting.module))values.remove(setting.id);
        return ConfigCodec.encode(json);
    }
    static String history(ConfigSnapshot snapshot){
        var json=ConfigCodec.object(snapshot);json.remove("nickname");json.remove("menuBindingVersion");json.remove("menuAppearance");return ConfigCodec.encode(json);
    }
}
