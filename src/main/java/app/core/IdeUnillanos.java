package app.core;

import app.contracts.Plugin;
import app.contracts.PluginContext;
import app.dto.PluginMessage;
import app.dto.PluginRequest;
import app.dto.PluginResult;
import app.plugins.highlight.SyntaxHighlightPlugin;
import app.plugins.search.SearchTextPlugin;
import app.plugins.wordcount.WordCountPlugin;
import app.plugins.wordlist.UniqueWordsPlugin;
import app.services.KeywordDictionaryService;
import app.services.PositionLocatorService;
import app.services.StopWordsService;
import app.services.TextTokenizerService;
import app.services.WordNormalizationService;

import java.util.ArrayList;
import java.util.List;

public class IdeUnillanos {
    private final PluginRegistry registry;
    private final PluginContext context;

    public IdeUnillanos() {
        this.registry = new PluginRegistry();
        this.context = new PluginContext();
        registerServices();
        registerPlugins();
    }

    private void registerServices() {
        context.registerService(TextTokenizerService.class, new TextTokenizerService());
        context.registerService(WordNormalizationService.class, new WordNormalizationService());
        context.registerService(StopWordsService.class, new StopWordsService());
        context.registerService(PositionLocatorService.class, new PositionLocatorService());
        context.registerService(KeywordDictionaryService.class, new KeywordDictionaryService());
    }

    private void registerPlugins() {
        registry.register(new SyntaxHighlightPlugin());
        registry.register(new UniqueWordsPlugin());
        registry.register(new SearchTextPlugin());
        registry.register(new WordCountPlugin());
    }

    public List<String> getPluginNames() {
        List<String> names = new ArrayList<>();
        for (Plugin plugin : registry.getAll()) {
            names.add(plugin.getName());
        }
        return names;
    }

    public PluginResult executePlugin(String pluginName, PluginRequest request) {
        Plugin plugin = registry.get(pluginName);
        if (plugin == null) {
            return new PluginResult(pluginName, "Error", List.of(),
                    List.of(new PluginMessage(PluginMessage.Type.ERROR, "Kernel",
                            "Plugin no encontrado: " + pluginName)));
        }
        try {
            return plugin.execute(request, context);
        } catch (Exception ex) {
            return new PluginResult(pluginName, "Error", List.of(),
                    List.of(new PluginMessage(PluginMessage.Type.ERROR, pluginName,
                            "Error ejecutando plugin: " + ex.getMessage())));
        }
    }
}
