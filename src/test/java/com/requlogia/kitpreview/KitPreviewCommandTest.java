package com.requlogia.kitpreview;

import com.requlogia.kitpreview.provider.KitSummary;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KitPreviewCommandTest {
    private final KitSummary essentials = new KitSummary("essentials", "yemek", "Yemek", true, List.of());
    private final KitSummary cmi = new KitSummary("cmi", "yemek", "Yemek", true, List.of());

    @Test
    void singleProviderSuggestsTheKitNameByPrefix() {
        assertEquals(List.of("yemek"), KitPreviewCommand.kitSuggestions(List.of(essentials), "YE", false));
    }

    @Test
    void multipleProvidersKeepQualifiedIdsEvenIfOnlyOneKitIsVisible() {
        assertEquals(List.of("essentials:yemek", "cmi:yemek"),
                KitPreviewCommand.kitSuggestions(List.of(essentials, cmi), "", true));
        assertEquals(List.of("essentials:yemek"), KitPreviewCommand.kitSuggestions(List.of(essentials), "", true));
    }

    @Test
    void explicitlyTypedProviderPrefixStillCompletesWithOneProvider() {
        assertEquals(List.of("essentials:yemek"),
                KitPreviewCommand.kitSuggestions(List.of(essentials), "Essentials:ye", false));
    }
}
