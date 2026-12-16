package com.ec.platform.config;

import com.ec.platform.address.Address;
import com.ec.platform.address.AddressRepository;
import com.ec.platform.catalog.Category;
import com.ec.platform.catalog.CategoryRepository;
import com.ec.platform.catalog.Shop;
import com.ec.platform.catalog.ShopRepository;
import com.ec.platform.catalog.ShopStatus;
import com.ec.platform.catalog.Sku;
import com.ec.platform.catalog.Spu;
import com.ec.platform.catalog.SpuRepository;
import com.ec.platform.catalog.SpuStatus;
import com.ec.platform.menu.DailyMenu;
import com.ec.platform.menu.DailyMenuItem;
import com.ec.platform.menu.DailyMenuItemRepository;
import com.ec.platform.menu.DailyMenuRepository;
import com.ec.platform.prep.SpuIngredient;
import com.ec.platform.prep.SpuIngredientRepository;
import com.ec.platform.user.Role;
import com.ec.platform.user.User;
import com.ec.platform.user.UserRepository;
import com.ec.platform.user.UserStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@ConditionalOnProperty(name = "ec.seed.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private static final String DEFAULT_RETURN_ADDRESS =
            "上海市徐汇区漕溪北路 88 号 6 楼 601（轻食小铺退货处）";

    private final UserRepository userRepository;
    private final ShopRepository shopRepository;
    private final CategoryRepository categoryRepository;
    private final SpuRepository spuRepository;
    private final AddressRepository addressRepository;
    private final DailyMenuRepository dailyMenuRepository;
    private final DailyMenuItemRepository dailyMenuItemRepository;
    private final SpuIngredientRepository spuIngredientRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        seedUsers();
        Shop shop = seedShop();
        ensureShopReturnAddress(shop);
        bindMerchantToShop(shop);
        Shop secondShop = seedSecondShop();
        bindSecondMerchant(secondShop);
        Map<String, Category> categories = seedCategories();
        seedBaseProducts(shop, secondShop, categories);
        seedExpandedProducts(shop, secondShop, categories);
        seedDailyMenu(shop);
        seedDailyMenu(secondShop);
        seedRecipes(shop);
        seedConsumerAddress();
    }

    /**
     * 演示配方：让备餐采购单开箱就有数据。只在一张配方都没有时写入，
     * 商家后续在备餐中心修改即可，不会被启动覆盖。
     */
    private void seedRecipes(Shop shop) {
        if (spuIngredientRepository.count() > 0) {
            return;
        }
        Map<String, List<RecipeSeed>> recipes = new LinkedHashMap<>();
        recipes.put("香煎鸡胸藜麦碗", List.of(
                new RecipeSeed("鸡胸肉", "0.15", "kg"),
                new RecipeSeed("藜麦", "0.08", "kg"),
                new RecipeSeed("溏心蛋", "1", "个"),
                new RecipeSeed("混合时蔬", "0.12", "kg"),
                new RecipeSeed("油醋汁", "0.03", "L")
        ));
        recipes.put("牛油果鲜虾沙拉", List.of(
                new RecipeSeed("鲜虾", "0.12", "kg"),
                new RecipeSeed("牛油果", "0.5", "个"),
                new RecipeSeed("混合生菜", "0.15", "kg"),
                new RecipeSeed("小番茄", "0.08", "kg"),
                new RecipeSeed("柠檬油醋汁", "0.03", "L")
        ));
        recipes.put("南瓜浓汤配全麦面包", List.of(
                new RecipeSeed("南瓜", "0.3", "kg"),
                new RecipeSeed("全麦面包", "1", "片"),
                new RecipeSeed("淡奶油", "0.05", "L")
        ));
        recipes.put("冷萃茉莉茶", List.of(
                new RecipeSeed("茉莉花茶", "0.01", "kg"),
                new RecipeSeed("饮用水", "0.4", "L"),
                new RecipeSeed("冰块", "0.15", "kg")
        ));
        recipes.put("照烧鸡腿糙米饭", List.of(
                new RecipeSeed("去骨鸡腿", "0.18", "kg"),
                new RecipeSeed("糙米", "0.08", "kg"),
                new RecipeSeed("西兰花", "0.1", "kg"),
                new RecipeSeed("照烧汁", "0.04", "L")
        ));
        recipes.put("希腊酸奶莓果杯", List.of(
                new RecipeSeed("希腊酸奶", "0.15", "kg"),
                new RecipeSeed("蓝莓", "0.05", "kg"),
                new RecipeSeed("草莓", "0.05", "kg"),
                new RecipeSeed("坚果碎", "0.015", "kg")
        ));
        recipes.put("罗勒番茄意面", List.of(
                new RecipeSeed("意面", "0.1", "kg"),
                new RecipeSeed("番茄", "0.2", "kg"),
                new RecipeSeed("罗勒", "0.01", "kg"),
                new RecipeSeed("橄榄油", "0.02", "L")
        ));
        recipes.put("黑椒牛肉卷", List.of(
                new RecipeSeed("牛肉", "0.12", "kg"),
                new RecipeSeed("全麦饼皮", "1", "张"),
                new RecipeSeed("洋葱", "0.05", "kg"),
                new RecipeSeed("生菜", "0.04", "kg"),
                new RecipeSeed("黑椒汁", "0.03", "L")
        ));

        List<SpuIngredient> rows = new ArrayList<>();
        for (Spu spu : spuRepository.findByShopIdAndStatusOrderByIdDesc(shop.getId(), SpuStatus.ON_SALE)) {
            List<RecipeSeed> seeds = recipes.get(spu.getTitle());
            if (seeds == null) {
                continue;
            }
            int sortOrder = 0;
            for (RecipeSeed seed : seeds) {
                SpuIngredient ingredient = new SpuIngredient();
                ingredient.setSpuId(spu.getId());
                ingredient.setName(seed.name());
                ingredient.setQuantityPerPortion(new BigDecimal(seed.quantity()));
                ingredient.setUnit(seed.unit());
                ingredient.setSortOrder(sortOrder++);
                rows.add(ingredient);
            }
        }
        if (!rows.isEmpty()) {
            spuIngredientRepository.saveAll(rows);
            log.info("Seeded {} recipe rows for shop {}", rows.size(), shop.getId());
        }
    }

    private record RecipeSeed(String name, String quantity, String unit) {
    }

    private void seedDailyMenu(Shop shop) {
        LocalDate today = LocalDate.now();
        List<Spu> products = spuRepository.findByShopIdOrderByIdAsc(shop.getId()).stream()
                .filter(spu -> spu.getStatus() == SpuStatus.ON_SALE)
                .toList();
        if (products.isEmpty()) {
            return;
        }

        int targetLimit = shop.getId() == 1L ? 10 : 8;
        Map<Long, Integer> quotas = shop.getId() == 1L
                ? Map.of(1L, 30, 2L, 20, 3L, 20, 5L, 18, 6L, 15, 8L, 25)
                : Map.of();

        DailyMenu menu = dailyMenuRepository.findByShopIdAndMenuDate(shop.getId(), today)
                .orElseGet(() -> {
                    DailyMenu created = new DailyMenu();
                    created.setShopId(shop.getId());
                    created.setMenuDate(today);
                    created.setCutoffAt(today.atTime(23, 59, 59));
                    created.setPickupNote("今日 23:59 前下单 · 到店自提 12:00—13:00");
                    created.setPublished(true);
                    return dailyMenuRepository.save(created);
                });

        List<DailyMenuItem> existingItems =
                dailyMenuItemRepository.findByMenuIdOrderBySortOrderAscIdAsc(menu.getId());
        if (existingItems.size() >= targetLimit) {
            return;
        }
        Set<Long> existingSpuIds = existingItems.stream()
                .map(DailyMenuItem::getSpuId)
                .collect(Collectors.toCollection(HashSet::new));
        int nextSort = existingItems.stream()
                .mapToInt(DailyMenuItem::getSortOrder)
                .max()
                .orElse(0) + 1;

        List<Spu> orderedCandidates = new ArrayList<>();
        if (shop.getId() == 1L) {
            products.stream()
                    .filter(spu -> quotas.containsKey(spu.getId()))
                    .forEach(orderedCandidates::add);
            products.stream()
                    .filter(spu -> !quotas.containsKey(spu.getId())
                            && spu.getId() != 4L && spu.getId() != 7L)
                    .forEach(orderedCandidates::add);
        } else {
            orderedCandidates.addAll(products);
        }

        int added = 0;
        for (Spu spu : orderedCandidates) {
            if (existingItems.size() + added >= targetLimit) {
                break;
            }
            if (!existingSpuIds.add(spu.getId())) {
                continue;
            }
            DailyMenuItem item = new DailyMenuItem();
            item.setMenuId(menu.getId());
            item.setSpuId(spu.getId());
            item.setQuota(quotas.getOrDefault(spu.getId(), 20));
            item.setSoldCount(0);
            item.setSortOrder(nextSort++);
            dailyMenuItemRepository.save(item);
            added++;
        }
        if (added > 0) {
            log.info("Seeded {} today's daily menu items for shop {} (total {})",
                    added, shop.getId(), existingItems.size() + added);
        }
    }

    private void seedUsers() {
        if (userRepository.count() == 0) {
            userRepository.save(createUser("consumer", "Consumer@123", Role.CONSUMER, "小达", null));
            userRepository.save(createUser("merchant", "Merchant@123", Role.MERCHANT, "轻食小铺", null));
            userRepository.save(createUser("admin", "Admin@123", Role.ADMIN, "平台管理员", null));
            log.info("Seeded demo users: consumer / merchant / admin");
        }

        userRepository.findByUsername("consumer").ifPresent(user -> {
            if (user.getPhone() == null || user.getPhone().isBlank()) {
                user.setPhone("13800001234");
                userRepository.save(user);
            }
        });
    }

    private Shop seedShop() {
        Shop shop = shopRepository.findFirstByOrderByIdAsc().orElseGet(() -> {
            Shop created = new Shop();
            created.setName("轻食小铺");
            created.setIntro("新鲜、轻负担的日常餐食，适合工作日午间与下午茶。");
            created.setContact("营业时间 10:00–20:00");
            created.setReturnAddress(DEFAULT_RETURN_ADDRESS);
            created.setStatus(ShopStatus.ACTIVE);
            Shop saved = shopRepository.save(created);
            log.info("Seeded demo shop: {}", saved.getName());
            return saved;
        });
        if (shop.getStatus() == null) {
            shop.setStatus(ShopStatus.ACTIVE);
            shop = shopRepository.save(shop);
        }
        return shop;
    }

    private Shop seedSecondShop() {
        return shopRepository.findFirstByName("暖谷食堂").orElseGet(() -> {
            Shop shop = new Shop();
            shop.setName("暖谷食堂");
            shop.setIntro("暖胃家常饭，适合想吃一顿热乎的午间。");
            shop.setContact("营业时间 10:30–20:30");
            shop.setReturnAddress("上海市徐汇区漕溪北路 90 号 1 楼（暖谷食堂退货处）");
            shop.setStatus(ShopStatus.ACTIVE);
            Shop saved = shopRepository.save(shop);
            log.info("Seeded second demo shop: {}", saved.getName());
            return saved;
        });
    }

    private void bindSecondMerchant(Shop shop) {
        userRepository.findByUsername("merchant2").ifPresentOrElse(user -> {
            if (!shop.getId().equals(user.getShopId())) {
                user.setShopId(shop.getId());
                userRepository.save(user);
            }
        }, () -> {
            User user = createUser("merchant2", "Merchant@123", Role.MERCHANT,
                    "暖谷食堂", shop.getId());
            userRepository.save(user);
            log.info("Seeded second merchant account: merchant2");
        });
    }

    private void ensureShopReturnAddress(Shop shop) {
        if (shop.getReturnAddress() == null || shop.getReturnAddress().isBlank()) {
            shop.setReturnAddress(DEFAULT_RETURN_ADDRESS);
            shopRepository.save(shop);
            log.info("Updated demo shop return address");
        }
    }

    private void bindMerchantToShop(Shop shop) {
        userRepository.findByUsername("merchant").ifPresent(user -> {
            if (!shop.getId().equals(user.getShopId())) {
                user.setShopId(shop.getId());
                userRepository.save(user);
            }
        });
    }

    private Map<String, Category> seedCategories() {
        if (categoryRepository.count() == 0) {
            List<Category> categories = List.of(
                    createCategory("轻食沙拉", 1),
                    createCategory("谷物碗", 2),
                    createCategory("汤品", 3),
                    createCategory("热食", 4),
                    createCategory("饮品", 5)
            );
            categoryRepository.saveAll(categories);
            log.info("Seeded {} categories", categories.size());
        }

        Map<String, Category> result = new LinkedHashMap<>();
        categoryRepository.findByActiveTrueOrderBySortOrderAscIdAsc()
                .forEach(category -> result.put(category.getName(), category));
        return result;
    }

    private void seedBaseProducts(Shop shop, Shop secondShop, Map<String, Category> categories) {
        if (categories.isEmpty()) {
            log.warn("No categories found, skip product seeding");
            return;
        }
        saveMissingProducts(shop, List.of(
                createProduct(shop, categories.get("谷物碗"),
                        "香煎鸡胸藜麦碗", "高蛋白 · 低负担 · 现做",
                        "香煎鸡胸配藜麦、时蔬与溏心蛋，酱汁分装，适合工作日午餐。",
                        "/products/quinoa-bowl.svg",
                        List.of(
                                new SkuSeed("标准份", 3200, 30),
                                new SkuSeed("加量份", 3900, 12)
                        ), 480, 35, 45, 16, "蛋",
                        "HIGH_PROTEIN,LOW_CALORIE", "FAT_LOSS,MUSCLE_GAIN,BALANCED"),
                createProduct(shop, categories.get("轻食沙拉"),
                        "牛油果鲜虾沙拉", "清爽 · 弹嫩 · 油醋汁",
                        "牛油果、鲜虾、混合生菜与小番茄，搭配柠檬油醋汁。",
                        "/products/shrimp-salad.svg",
                        List.of(
                                new SkuSeed("标准份", 2900, 25),
                                new SkuSeed("大份", 3500, 0)
                        ), 360, 24, 22, 22, "甲壳类",
                        "HIGH_PROTEIN,GLUTEN_FREE,DAIRY_FREE", "FAT_LOSS,BALANCED"),
                createProduct(shop, categories.get("汤品"),
                        "南瓜浓汤配全麦面包", "温热 · 绵密 · 低糖",
                        "烤南瓜打成的浓汤，搭配一片全麦面包，秋冬午间很合适。",
                        "/products/pumpkin-soup.svg",
                        List.of(new SkuSeed("标准份", 2200, 20)),
                        320, 9, 48, 11, "麸质,乳制品",
                        "VEGETARIAN", "BALANCED"),
                createProduct(shop, categories.get("饮品"),
                        "冷萃茉莉茶", "无糖 · 清香 · 冰饮",
                        "冷萃茉莉花茶，无糖无奶，适合搭配重口味主食。",
                        "/products/jasmine-tea.svg",
                        List.of(
                                new SkuSeed("中杯", 1200, 50),
                                new SkuSeed("大杯", 1500, 40)
                        ), 5, 0, 1, 0, null,
                        "VEGETARIAN,GLUTEN_FREE,DAIRY_FREE,LOW_CALORIE", "BALANCED"),
                createProduct(shop, categories.get("谷物碗"),
                        "照烧鸡腿糙米饭", "酱香 · 饱腹 · 现煎",
                        "去骨鸡腿排照烧，配糙米、玉米与西兰花，酱汁单独分装。",
                        "/products/teriyaki-bowl.svg",
                        List.of(new SkuSeed("标准份", 3000, 18)),
                        560, 32, 62, 18, "大豆,麸质",
                        "HIGH_PROTEIN", "MUSCLE_GAIN,BALANCED"),
                createProduct(shop, categories.get("轻食沙拉"),
                        "希腊酸奶莓果杯", "酸甜 · 高蛋白 · 下午茶",
                        "希腊酸奶搭配蓝莓、草莓与少量坚果碎，适合下午加餐。",
                        "/products/yogurt.svg",
                        List.of(new SkuSeed("标准份", 1800, 15)),
                        260, 18, 28, 8, "乳制品,坚果",
                        "HIGH_PROTEIN,VEGETARIAN,GLUTEN_FREE", "FAT_LOSS,BALANCED"),
                createProduct(shop, categories.get("热食"),
                        "罗勒番茄意面", "素食 · 番茄 · 罗勒",
                        "慢熬番茄酱汁配罗勒叶，可选标准份，现煮出餐。",
                        "/products/pasta.svg",
                        List.of(new SkuSeed("标准份", 2800, 16)),
                        430, 14, 68, 11, "麸质",
                        "VEGETARIAN", "BALANCED"),
                createProduct(shop, categories.get("热食"),
                        "黑椒牛肉卷", "现卷 · 黑椒 · 可双份",
                        "黑椒牛肉、洋葱与生菜卷入全麦饼皮，适合外带。",
                        "/products/beef-wrap.svg",
                        List.of(
                                new SkuSeed("标准份", 2600, 22),
                                new SkuSeed("双份", 4200, 10)
                        ), 520, 28, 46, 24, "麸质,乳制品",
                        "HIGH_PROTEIN", "MUSCLE_GAIN,BALANCED")
        ));

        saveMissingProducts(secondShop, List.of(
                createProduct(secondShop, categories.get("谷物碗"),
                        "暖谷菌菇鸡腿饭", "热乎 · 菌菇 · 现煎",
                        "香煎鸡腿排配菌菇、糙米与时蔬，酱汁分装。",
                        "/products/teriyaki-bowl.svg",
                        List.of(new SkuSeed("标准份", 3000, 20)),
                        520, 30, 58, 18, "大豆,麸质",
                        "HIGH_PROTEIN", "MUSCLE_GAIN,BALANCED"),
                createProduct(secondShop, categories.get("汤品"),
                        "番茄牛腩汤", "慢炖 · 酸甜 · 暖胃",
                        "番茄与牛腩慢炖，配一小份米饭，适合午间。",
                        "/products/pumpkin-soup.svg",
                        List.of(new SkuSeed("标准份", 2600, 18)),
                        380, 26, 34, 14, "乳制品",
                        "HIGH_PROTEIN,GLUTEN_FREE", "BALANCED"),
                createProduct(secondShop, categories.get("饮品"),
                        "桂花乌龙茶", "清香 · 无糖 · 冰饮",
                        "桂花窨制乌龙茶，无糖无奶。",
                        "/products/jasmine-tea.svg",
                        List.of(new SkuSeed("中杯", 1300, 40)),
                        8, 0, 2, 0, null,
                        "VEGETARIAN,GLUTEN_FREE,DAIRY_FREE,LOW_CALORIE", "BALANCED"),
                createProduct(secondShop, categories.get("热食"),
                        "照烧豆腐饭", "素食 · 酱香 · 饱腹",
                        "照烧豆腐配糙米与西兰花，酱汁单独分装。",
                        "/products/pasta.svg",
                        List.of(new SkuSeed("标准份", 2400, 16)),
                        420, 18, 56, 12, "大豆,麸质",
                        "VEGETARIAN", "BALANCED")
        ));
    }

    private void seedExpandedProducts(Shop shop, Shop secondShop, Map<String, Category> categories) {
        if (categories.isEmpty()) {
            return;
        }
        saveMissingProducts(shop, List.of(
                createProduct(shop, categories.get("谷物碗"),
                        "地中海烤鸡彩蔬碗", "高蛋白 · 无麸质 · 无乳制品",
                        "迷迭香烤鸡胸配彩椒、西葫芦与三色藜麦，纯净无麸质、无乳制品。",
                        "/products/quinoa-bowl.svg",
                        List.of(
                                new SkuSeed("标准份", 3400, 24),
                                new SkuSeed("双蛋白份", 4200, 12)
                        ), 440, 34, 38, 14, null,
                        "HIGH_PROTEIN,GLUTEN_FREE,DAIRY_FREE,LOW_CALORIE", "FAT_LOSS,MUSCLE_GAIN,BALANCED"),
                createProduct(shop, categories.get("轻食沙拉"),
                        "牛油果鹰嘴豆素食沙拉", "素食 · 高纤维 · 低卡",
                        "鹰嘴豆、牛油果、苦菊与紫甘蓝现拌，无蛋奶麸质，适合纯素与控卡。",
                        "/products/shrimp-salad.svg",
                        List.of(new SkuSeed("标准份", 2500, 22)),
                        340, 16, 36, 15, null,
                        "VEGETARIAN,GLUTEN_FREE,DAIRY_FREE,LOW_CALORIE", "FAT_LOSS,SUGAR_CONTROL,BALANCED"),
                createProduct(shop, categories.get("汤品"),
                        "菌菇海带豆腐清汤", "温热 · 素食 · 鲜甜",
                        "口蘑、海带结与嫩豆腐慢火熬煮，暖胃低脂，不含乳制品与麸质。",
                        "/products/pumpkin-soup.svg",
                        List.of(new SkuSeed("标准份", 1800, 24)),
                        140, 9, 14, 5, "大豆",
                        "VEGETARIAN,LOW_CALORIE,DAIRY_FREE,GLUTEN_FREE", "FAT_LOSS,SUGAR_CONTROL,BALANCED"),
                createProduct(shop, categories.get("饮品"),
                        "冷泡青提乌龙茶", "无糖 · 清爽 · 零过敏原",
                        "高山乌龙冷萃融合青提鲜香，零糖低卡、无常见过敏原。",
                        "/products/jasmine-tea.svg",
                        List.of(
                                new SkuSeed("标准杯", 1400, 45),
                                new SkuSeed("大杯", 1700, 30)
                        ), 10, 0, 2, 0, null,
                        "VEGETARIAN,GLUTEN_FREE,DAIRY_FREE,LOW_CALORIE", "FAT_LOSS,SUGAR_CONTROL,BALANCED")
        ));

        saveMissingProducts(secondShop, List.of(
                createProduct(secondShop, categories.get("谷物碗"),
                        "黑椒嫩牛糙米碗", "高蛋白 · 增肌 · 暖食",
                        "现炒黑椒牛柳搭配三色糙米、玉米与烤时蔬，饱腹感强。",
                        "/products/teriyaki-bowl.svg",
                        List.of(
                                new SkuSeed("标准份", 3600, 22),
                                new SkuSeed("加肉份", 4500, 10)
                        ), 540, 36, 52, 18, "大豆",
                        "HIGH_PROTEIN,DAIRY_FREE", "MUSCLE_GAIN,BALANCED"),
                createProduct(secondShop, categories.get("谷物碗"),
                        "香煎三文鱼藜麦碗", "高蛋白 · 无麸质 · 无乳制品",
                        "挪威三文鱼香煎搭配白藜麦与秋葵，富含优质 Omega-3 脂肪酸。",
                        "/products/quinoa-bowl.svg",
                        List.of(new SkuSeed("标准份", 4200, 16)),
                        490, 33, 38, 22, null,
                        "HIGH_PROTEIN,GLUTEN_FREE,DAIRY_FREE", "FAT_LOSS,MUSCLE_GAIN,BALANCED"),
                createProduct(secondShop, categories.get("轻食沙拉"),
                        "泰式青柠鲜虾沙拉", "低卡 · 高蛋白 · 酸辣开胃",
                        "大颗鲜虾与脆嫩芽苗菜配青柠鱼露轻拌，清爽无乳制品。",
                        "/products/shrimp-salad.svg",
                        List.of(new SkuSeed("标准份", 3100, 20)),
                        330, 25, 24, 14, "甲壳类",
                        "LOW_CALORIE,HIGH_PROTEIN,GLUTEN_FREE,DAIRY_FREE", "FAT_LOSS,SUGAR_CONTROL,BALANCED"),
                createProduct(secondShop, categories.get("汤品"),
                        "板栗南瓜鸡肉暖汤", "温热 · 高蛋白 · 无过敏原",
                        "粉糯板栗南瓜与鸡胸肉丝同煮，低脂高蛋白且无常见过敏原。",
                        "/products/pumpkin-soup.svg",
                        List.of(new SkuSeed("标准份", 2500, 20)),
                        290, 22, 32, 8, null,
                        "HIGH_PROTEIN,GLUTEN_FREE,DAIRY_FREE,LOW_CALORIE", "FAT_LOSS,SUGAR_CONTROL,BALANCED"),
                createProduct(secondShop, categories.get("轻食沙拉"),
                        "低脂黑芝麻燕麦酸奶杯", "素食 · 轻甜 · 下午茶",
                        "无糖酸奶铺底，配烤燕麦片与现磨黑芝麻酱，顺滑低负担。",
                        "/products/yogurt.svg",
                        List.of(new SkuSeed("标准份", 1900, 18)),
                        250, 15, 30, 7, "乳制品,麸质",
                        "VEGETARIAN,LOW_CALORIE", "FAT_LOSS,BALANCED"),
                createProduct(secondShop, categories.get("热食"),
                        "香烤鸡胸全麦卷", "高蛋白 · 外带方便 · 无乳制品",
                        "烤鸡胸条、紫生菜与牛油果酱卷入全麦薄饼，无芝士乳制品。",
                        "/products/beef-wrap.svg",
                        List.of(new SkuSeed("标准份", 2700, 24)),
                        460, 31, 44, 16, "麸质",
                        "HIGH_PROTEIN,DAIRY_FREE", "MUSCLE_GAIN,FAT_LOSS,BALANCED")
        ));
    }

    private void saveMissingProducts(Shop shop, List<Spu> candidates) {
        Set<String> existingTitles = spuRepository.findByShopIdOrderByIdAsc(shop.getId()).stream()
                .map(Spu::getTitle)
                .collect(Collectors.toCollection(HashSet::new));
        List<Spu> toSave = candidates.stream()
                .filter(spu -> !existingTitles.contains(spu.getTitle()))
                .toList();
        if (!toSave.isEmpty()) {
            spuRepository.saveAll(toSave);
            log.info("Seeded {} products for shop {}", toSave.size(), shop.getName());
        }
    }

    private void seedConsumerAddress() {
        userRepository.findByUsername("consumer").ifPresent(user -> {
            if (addressRepository.countByUserId(user.getId()) > 0) {
                return;
            }
            Address address = new Address();
            address.setUserId(user.getId());
            address.setReceiver("小达");
            address.setPhone("13800001234");
            address.setAddressLine("上海市徐汇区漕溪北路 88 号 6 楼 601");
            address.setDefault(true);
            addressRepository.save(address);
            log.info("Seeded default address for consumer");
        });
    }

    private User createUser(String username, String rawPassword, Role role, String nickname, Long shopId) {
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        user.setNickname(nickname);
        user.setStatus(UserStatus.ACTIVE);
        user.setShopId(shopId);
        return user;
    }

    private Category createCategory(String name, int sortOrder) {
        Category category = new Category();
        category.setName(name);
        category.setSortOrder(sortOrder);
        category.setActive(true);
        return category;
    }

    private Spu createProduct(Shop shop, Category category, String title, String subtitle,
                              String description, String mainImage, List<SkuSeed> skus,
                              int calories, int proteinGrams, int carbsGrams, int fatGrams,
                              String allergens, String dietTags, String goalTags) {
        Spu spu = new Spu();
        spu.setShop(shop);
        spu.setCategory(category);
        spu.setTitle(title);
        spu.setSubtitle(subtitle);
        spu.setDescription(description);
        spu.setMainImage(mainImage);
        spu.setCalories(calories);
        spu.setProteinGrams(proteinGrams);
        spu.setCarbsGrams(carbsGrams);
        spu.setFatGrams(fatGrams);
        spu.setAllergens(allergens);
        spu.setDietTags(dietTags);
        spu.setGoalTags(goalTags);
        spu.setStatus(SpuStatus.ON_SALE);
        for (SkuSeed seed : skus) {
            Sku sku = new Sku();
            sku.setName(seed.name());
            sku.setPriceCents(seed.priceCents());
            sku.setStock(seed.stock());
            sku.setActive(true);
            spu.addSku(sku);
        }
        return spu;
    }

    private record SkuSeed(String name, long priceCents, int stock) {
    }
}
