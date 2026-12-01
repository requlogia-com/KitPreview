package com.requlogia.kitpreview;

import com.requlogia.kitpreview.provider.KitSummary;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KitPreviewCommandTest {
    private final KitSummary essentials = new KitSummary("essentials", "yemek", "Yemek", true, Collections.emptyList());
    private final KitSummary cmi = new KitSummary("cmi", "yemek", "Yemek", true, Collections.emptyList());

    @Test
    void singleProviderSuggestsTheKitNameByPrefix() {
        assertEquals(Collections.singletonList("yemek"),
                KitPreviewCommand.kitSuggestions(Collections.singletonList(essentials), "YE", false));
    }

    @Test
    void multipleProvidersKeepQualifiedIdsEvenIfOnlyOneKitIsVisible() {
        assertEquals(Arrays.asList("essentials:yemek", "cmi:yemek"),
                KitPreviewCommand.kitSuggestions(Arrays.asList(essentials, cmi), "", true));
        assertEquals(Collections.singletonList("essentials:yemek"),
                KitPreviewCommand.kitSuggestions(Collections.singletonList(essentials), "", true));
    }

    @Test
    void explicitlyTypedProviderPrefixStillCompletesWithOneProvider() {
        assertEquals(Collections.singletonList("essentials:yemek"),
                KitPreviewCommand.kitSuggestions(Collections.singletonList(essentials), "Essentials:ye", false));
    }
}
