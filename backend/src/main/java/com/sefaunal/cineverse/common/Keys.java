package com.sefaunal.cineverse.common;

import java.text.Normalizer;
import java.util.Locale;

/** Karşılaştırma anahtarları. Hem benzersizlik hem arama bunları kullanır ki ikisi aynı adları eşit saysın. */
public final class Keys {

    private Keys() {
    }

    /**
     * Film, oyuncu, tür ve dil adları için. Dört i harfi (I, ı, İ, i) tek harf sayılır: "YILDIZ" ile "Yıldız"
     * aynı addır ve bunu hiçbir tek yerel ayarın küçük harf kuralı İngilizce adları bozmadan sağlamaz.
     */
    public static String ofName(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFC)
                .replaceAll("[\\s\\p{Z}\\p{Cntrl}]+", " ")
                .strip()
                .replaceAll("[Iıİ]|i\\u0307", "i")
                .toLowerCase(Locale.ROOT);
    }

    /** Kullanıcı adı ve e-posta için. */
    public static String ofAccount(String value) {
        return value.toLowerCase(Locale.ROOT);
    }
}
