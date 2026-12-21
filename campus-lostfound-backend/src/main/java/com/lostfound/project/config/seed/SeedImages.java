package com.lostfound.project.config.seed;

import java.util.List;
import java.util.Map;

/** 内置物品图片的本地资源映射，用户头像单独维护。 */
public final class SeedImages {
    private static final Map<String, String> ITEM_URLS = Map.ofEntries(
            java.util.Map.entry("1606220945770-b5b6c2c55bf1", "/uploads/demo/images/earbuds.jpg"),
            java.util.Map.entry("1624144021636-4c114075a41b", "/uploads/demo/images/umbrella-blue.webp"),
            java.util.Map.entry("1687363714985-990685339050", "/uploads/demo/images/key-bear.webp"),
            java.util.Map.entry("1519692933481-e162a57d6721", "/uploads/demo/images/umbrella-black.webp"),
            java.util.Map.entry("1512820790803-83ca734da794", "/uploads/demo/images/math-book.jpg"),
            java.util.Map.entry("1455390582262-044cdead277a", "/uploads/demo/images/notebook.jpg"),
            java.util.Map.entry("1524578271613-d550eacf6090", "/uploads/demo/images/threebody.jpg"),
            java.util.Map.entry("1556821840-3a63f95609a7", "/uploads/demo/images/hoodie-gray.jpg"),
            java.util.Map.entry("1602143407151-7111542de6e8", "/uploads/demo/images/mug-green-clean.png"),
            java.util.Map.entry("1546868871-7041f2a55e12", "/uploads/demo/images/band-black.jpg"),
            java.util.Map.entry("1649694901735-b33d3cf95236", "/uploads/demo/images/card-holder.jpg"),
            java.util.Map.entry("1613243555988-441166d4d6fd", "/uploads/demo/images/card-holder.jpg"),
            java.util.Map.entry("1505740420928-5e560c06d30e", "/uploads/demo/images/headphones-black.webp"),
            java.util.Map.entry("1591076482161-42ce6da69f67", "/uploads/demo/images/glasses-gold.webp"),
            java.util.Map.entry("1671376354112-6de3d08b97af", "/uploads/demo/images/card-holder.jpg"),
            java.util.Map.entry("1685886069739-c1b96bba7953", "/uploads/demo/images/bike-key.jpg"),
            java.util.Map.entry("1587145820098-23e484e69816", "/uploads/demo/images/usb-black.jpg"),
            java.util.Map.entry("1553062407-98eeb64c6a62", "/uploads/demo/images/backpack-navy.jpg"),
            java.util.Map.entry("1546519638-68e109498ffc", "/uploads/demo/images/basketball-clean.jpg"),
            java.util.Map.entry("1566554738544-d962991c3fee", "/uploads/demo/images/powerbank-green.jpg"),
            java.util.Map.entry("1583863788434-e58a36330cf0", "/uploads/demo/images/charger-white.jpg"),
            java.util.Map.entry("1590658268037-6bf12165a8df", "/uploads/demo/images/earbuds.jpg"),
            java.util.Map.entry("1583394838336-acd977736f90", "/uploads/demo/images/headphones-black.webp"),
            java.util.Map.entry("1612827733342-1d73971ef107", "/uploads/demo/images/umbrella-black.webp"),
            java.util.Map.entry("1544947950-fa07a98d237f", "/uploads/demo/images/threebody.jpg"),
            java.util.Map.entry("1543002588-bfa74002ed7e", "/uploads/demo/images/probability-book.png"),
            java.util.Map.entry("1563013544-824ae1b704d3", "/uploads/demo/images/card-holder.jpg"),
            java.util.Map.entry("1517677208171-0bc6725a3e60", "/uploads/demo/images/hoodie-gray.jpg"));
    private SeedImages() { }
    public static String item(String id) {
        String url = ITEM_URLS.get(id);
        if (url == null) throw new IllegalArgumentException("未登记的演示图片: " + id);
        return url;
    }
    public static List<String> items(String... ids) {
        return java.util.Arrays.stream(ids).map(SeedImages::item).toList();
    }
}
