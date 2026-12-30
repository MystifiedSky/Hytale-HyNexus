def queries(fixture=False):
    return {
        'get_hytale_version':None,
        'search_game_assets':'.png',
        'search_hytale_api':'JavaPlugin.class',
        'search_game_data':'Server/',
        'get_class_details':'com.hypixel.hytale.Main' if fixture else 'com.hypixel.hytale.server.core.plugin.JavaPlugin',
        'get_game_item':'Server/Item/Items/Armor/Adamantite/Armor_Adamantite_Chest.json',
        'get_npc_definition':'Server/NPC/Roles/Aquatic/Abyssal/Eel_Moray.json',
        'inspect_prefab':'Server/Prefabs/Blocksets/Blocksets_08.prefab.json',
        'get_ui_element_tree':'Common/UI/Custom/Pages/PrefabBrowser.ui',
        'get_ui_diagnostics':'Common/UI/Custom/Pages/PrefabBrowser.ui',
        'find_ui_templates':'Common/UI/Custom/Pages/PrefabBrowser.ui',
        'get_index_status':None,
        'get_server_compatibility':None,
    }
