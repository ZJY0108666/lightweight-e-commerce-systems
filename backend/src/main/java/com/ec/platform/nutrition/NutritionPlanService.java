package com.ec.platform.nutrition;

import com.ec.platform.catalog.Shop;
import com.ec.platform.catalog.ShopRepository;
import com.ec.platform.catalog.ShopStatus;
import com.ec.platform.catalog.Sku;
import com.ec.platform.catalog.Spu;
import com.ec.platform.catalog.SpuRepository;
import com.ec.platform.catalog.SpuStatus;
import com.ec.platform.common.BusinessException;
import com.ec.platform.health.HealthGoal;
import com.ec.platform.health.HealthProfileDto;
import com.ec.platform.health.HealthProfileService;
import com.ec.platform.menu.DailyMenuDto;
import com.ec.platform.menu.DailyMenuItemDto;
import com.ec.platform.menu.DailyMenuService;
import com.ec.platform.subscription.CreateSubscriptionRequest;
import com.ec.platform.subscription.MealSubscriptionService;
import com.ec.platform.subscription.SubscriptionDto;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 营养目标订阅：按健康档案、过敏原、饮食偏好，从店铺当日菜单/在售商品里
 * 为未来 7 天各选一道午餐，并把用户选中的天复用现有午餐订阅落单。
 */
@Service
public class NutritionPlanService {

    private static final int PLAN_DAYS = 7;
    private static final int DEFAULT_MEAL_CALORIES = 600;
    private static final int DEFAULT_MEAL_PROTEIN = 25;
    private static final int MIN_MEAL_CALORIES = 120;
    private static final int MAX_ALTERNATIVES = 3;
    private static final List<String> WEEKDAYS =
            List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");

    private final ShopRepository shopRepository;
    private final SpuRepository spuRepository;
    private final DailyMenuService dailyMenuService;
    private final HealthProfileService healthProfileService;
    private final MealSubscriptionService mealSubscriptionService;

    public NutritionPlanService(ShopRepository shopRepository,
                                SpuRepository spuRepository,
                                DailyMenuService dailyMenuService,
                                HealthProfileService healthProfileService,
                                MealSubscriptionService mealSubscriptionService) {
        this.shopRepository = shopRepository;
        this.spuRepository = spuRepository;
        this.dailyMenuService = dailyMenuService;
        this.healthProfileService = healthProfileService;
        this.mealSubscriptionService = mealSubscriptionService;
    }

    @Transactional(readOnly = true)
    public NutritionPlanDto plan(Long shopId, String goalRaw, LocalDate startDate) {
        Shop shop = requireActiveShop(shopId);
        HealthProfileDto profile = healthProfileService.getProfile();
        HealthGoal goal = resolveGoal(goalRaw, profile);
        HealthProfileService.Targets targets = profile.configured()
                ? healthProfileService.targetsFor(goal, profile.weightKg())
                : new HealthProfileService.Targets(1500, DEFAULT_MEAL_CALORIES, 60,
                        DEFAULT_MEAL_PROTEIN);
        int mealCarbs = carbTarget(goal, targets.mealCalories());

        LocalDate today = LocalDate.now();
        LocalDate start = startDate == null ? today : startDate;
        if (start.isBefore(today) || start.isAfter(today.plusDays(1))) {
            throw new BusinessException("营养计划只能从今天或明天开始");
        }

        Map<Long, Integer> repeatCount = new HashMap<>();
        Long previousSpuId = null;
        List<NutritionPlanDayDto> days = new ArrayList<>();
        for (int index = 0; index < PLAN_DAYS; index++) {
            LocalDate date = start.plusDays(index);
            DailyMenuDto menu = dailyMenuService.publicMenu(shopId, date);
            CandidateSet candidateSet = candidates(shop, menu);
            List<Candidate> allowed = candidateSet.candidates().stream()
                    .filter(candidate -> NutritionRules.allowed(
                            candidate.spu(), profile.allergens(), profile.dietTags()))
                    .toList();

            Long previousForDay = previousSpuId;
            List<RankedCandidate> ranked = allowed.stream()
                    .map(candidate -> new RankedCandidate(candidate, score(
                            candidate, goal, targets, mealCarbs, profile.dietTags(),
                            repeatCount, previousForDay)))
                    .sorted(Comparator.comparingInt(RankedCandidate::score).reversed()
                            .thenComparing(Comparator.comparingInt(
                                    (RankedCandidate rankedCandidate) ->
                                            rankedCandidate.candidate().proteinGrams()).reversed())
                            .thenComparingInt(rankedCandidate ->
                                    rankedCandidate.candidate().calories()))
                    .toList();

            Candidate selected = ranked.isEmpty() ? null : ranked.get(0).candidate();
            List<NutritionPlanDishDto> alternatives = ranked.stream()
                    .skip(1)
                    .limit(MAX_ALTERNATIVES)
                    .map(rankedCandidate -> toDish(rankedCandidate.candidate(), goal))
                    .toList();
            String note = dayNote(candidateSet, allowed, profile);
            if (selected != null) {
                repeatCount.merge(selected.spu().getId(), 1, Integer::sum);
                previousSpuId = selected.spu().getId();
            } else {
                previousSpuId = null;
            }
            days.add(new NutritionPlanDayDto(
                    date,
                    date.getDayOfWeek().name().substring(0, 3),
                    menu.published(),
                    selected == null ? null : toDish(selected, goal),
                    alternatives,
                    note
            ));
        }

        return new NutritionPlanDto(
                shop.getId(),
                shop.getName(),
                start,
                start.plusDays(PLAN_DAYS - 1),
                goal.name(),
                goal.getLabel(),
                profile.configured(),
                targets.dailyCalories(),
                targets.mealCalories(),
                targets.dailyProtein(),
                targets.mealProtein(),
                mealCarbs,
                profile.allergens(),
                profile.dietTags(),
                days,
                planNote(profile, targets, mealCarbs)
        );
    }

    @Transactional
    public PlanSubscribeResultDto subscribe(PlanSubscribeRequest request) {
        if (request == null || request.shopId() == null) {
            throw new BusinessException("请选择店铺");
        }
        if (request.quantity() < 1 || request.quantity() > 10) {
            throw new BusinessException("每餐份数需在 1—10 之间");
        }
        Shop shop = requireActiveShop(request.shopId());
        HealthProfileDto profile = healthProfileService.getProfile();
        List<PlanDaySelection> selections = request.days() == null ? List.of() : request.days();
        if (selections.isEmpty()) {
            throw new BusinessException("请至少选择一天");
        }

        LocalDate today = LocalDate.now();
        Set<LocalDate> dates = new HashSet<>();
        Set<String> weekdays = new HashSet<>();
        Map<Long, List<PlanDaySelection>> bySpu = new LinkedHashMap<>();
        for (PlanDaySelection selection : selections) {
            if (selection.date() == null || selection.spuId() == null) {
                throw new BusinessException("计划日期或菜品不能为空");
            }
            if (selection.date().isBefore(today) || selection.date().isAfter(today.plusDays(7))) {
                throw new BusinessException("计划日期必须在今天起 7 天内");
            }
            if (!dates.add(selection.date())) {
                throw new BusinessException("同一天只能选择一次");
            }
            String weekday = selection.date().getDayOfWeek().name().substring(0, 3);
            if (!weekdays.add(weekday)) {
                throw new BusinessException("同一星期只能选择一天");
            }
            Spu spu = spuRepository.findById(selection.spuId())
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "菜品不存在"));
            if (!spu.getShop().getId().equals(shop.getId()) || spu.getStatus() != SpuStatus.ON_SALE) {
                throw new BusinessException("菜品已下架或不属于该店铺");
            }
            if (!isMeal(spu, spu.getCalories())) {
                throw new BusinessException("该商品不适合作为午餐订阅");
            }
            if (!NutritionRules.allowed(spu, profile.allergens(), profile.dietTags())) {
                throw new BusinessException("「" + spu.getTitle() + "」不符合你的过敏原或饮食偏好");
            }
            bySpu.computeIfAbsent(selection.spuId(), key -> new ArrayList<>()).add(selection);
        }

        List<SubscriptionDto> created = new ArrayList<>();
        for (Map.Entry<Long, List<PlanDaySelection>> entry : bySpu.entrySet()) {
            List<PlanDaySelection> group = entry.getValue();
            List<String> codes = group.stream()
                    .map(selection -> selection.date().getDayOfWeek().name().substring(0, 3))
                    .distinct()
                    .sorted(Comparator.comparingInt(WEEKDAYS::indexOf))
                    .toList();
            LocalDate groupStart = group.stream()
                    .map(PlanDaySelection::date)
                    .min(LocalDate::compareTo)
                    .orElse(today);
            created.add(mealSubscriptionService.create(new CreateSubscriptionRequest(
                    entry.getKey(),
                    request.pickupSlot(),
                    codes,
                    groupStart,
                    request.quantity()
            )));
        }
        int totalPortions = created.stream()
                .mapToInt(subscription -> subscription.quantity() * subscription.weekdays().size())
                .sum();
        return new PlanSubscribeResultDto(
                created,
                "已创建 " + created.size() + " 个订阅，每周 " + totalPortions
                        + " 份；可随时在个人中心暂停或取消。",
                totalPortions
        );
    }

    private CandidateSet candidates(Shop shop, DailyMenuDto menu) {
        List<Candidate> fromMenu = new ArrayList<>();
        if (menu.published() && !menu.items().isEmpty()) {
            Map<Long, Spu> spus = spuRepository.findAllById(
                            menu.items().stream().map(DailyMenuItemDto::spuId).toList())
                    .stream()
                    .collect(Collectors.toMap(Spu::getId, Function.identity()));
            for (DailyMenuItemDto item : menu.items()) {
                if (item.soldOut()) {
                    continue;
                }
                Spu spu = spus.get(item.spuId());
                if (spu == null || !isMeal(spu, item.calories())) {
                    continue;
                }
                fromMenu.add(new Candidate(
                        spu,
                        item.title(),
                        item.subtitle(),
                        item.mainImage(),
                        item.calories(),
                        item.proteinGrams(),
                        spu.getCarbsGrams(),
                        spu.getFatGrams(),
                        item.priceCents()
                ));
            }
        }
        if (!fromMenu.isEmpty()) {
            return new CandidateSet(fromMenu, false);
        }

        List<Candidate> fallback = new ArrayList<>();
        for (Spu spu : spuRepository.findByShopIdAndStatusOrderByIdDesc(
                shop.getId(), SpuStatus.ON_SALE)) {
            if (!isMeal(spu, spu.getCalories())) {
                continue;
            }
            fallback.add(new Candidate(
                    spu,
                    spu.getTitle(),
                    spu.getSubtitle(),
                    spu.getMainImage(),
                    spu.getCalories(),
                    spu.getProteinGrams(),
                    spu.getCarbsGrams(),
                    spu.getFatGrams(),
                    minPrice(spu)
            ));
        }
        return new CandidateSet(fallback, true);
    }

    private int score(Candidate candidate,
                      HealthGoal goal,
                      HealthProfileService.Targets targets,
                      int mealCarbs,
                      List<String> dietPreferences,
                      Map<Long, Integer> repeatCount,
                      Long previousSpuId) {
        int score = 0;
        List<String> goalTags = NutritionRules.splitCsv(candidate.spu().getGoalTags());
        List<String> dietTags = NutritionRules.splitCsv(candidate.spu().getDietTags());
        if (goalTags.contains(goal.name())) {
            score += 20;
        }
        score += (int) Math.round(candidate.proteinGrams() * 100.0
                / Math.max(candidate.calories(), 1));
        if (dietPreferences.contains("HIGH_PROTEIN") && dietTags.contains("HIGH_PROTEIN")) {
            score += 6;
        }
        if (dietPreferences.contains("LOW_CALORIE") && dietTags.contains("LOW_CALORIE")) {
            score += 5;
        }
        if (dietPreferences.contains("VEGETARIAN") && dietTags.contains("VEGETARIAN")) {
            score += 4;
        }
        switch (goal) {
            case FAT_LOSS -> {
                if (candidate.calories() <= targets.mealCalories() * 0.9) {
                    score += 6;
                }
                if (candidate.calories() > targets.mealCalories() * 1.2) {
                    score -= 12;
                }
                if (dietTags.contains("LOW_CALORIE")) {
                    score += 5;
                }
            }
            case MUSCLE_GAIN -> {
                if (candidate.proteinGrams() >= targets.mealProtein()) {
                    score += 6;
                }
                if (candidate.proteinGrams() >= 25) {
                    score += 4;
                }
            }
            case SUGAR_CONTROL -> {
                if (candidate.carbsGrams() <= mealCarbs) {
                    score += 10;
                } else {
                    score -= Math.min(15, (candidate.carbsGrams() - mealCarbs) / 3);
                }
                if (dietTags.contains("LOW_CALORIE")) {
                    score += 4;
                }
                if (dietTags.contains("HIGH_PROTEIN")) {
                    score += 2;
                }
            }
            case BALANCED -> {
                score -= Math.abs(candidate.calories() - targets.mealCalories()) / 50;
                score -= Math.abs(candidate.proteinGrams() - targets.mealProtein()) / 10;
            }
        }
        score -= repeatCount.getOrDefault(candidate.spu().getId(), 0) * 12;
        if (previousSpuId != null && previousSpuId.equals(candidate.spu().getId())) {
            score -= 40;
        }
        return score;
    }

    private NutritionPlanDishDto toDish(Candidate candidate, HealthGoal goal) {
        List<String> dietTags = NutritionRules.splitCsv(candidate.spu().getDietTags());
        List<String> goalTags = NutritionRules.splitCsv(candidate.spu().getGoalTags());
        List<String> parts = new ArrayList<>();
        if (dietTags.contains("HIGH_PROTEIN")) {
            parts.add("高蛋白");
        }
        if (dietTags.contains("LOW_CALORIE")) {
            parts.add("低卡");
        }
        if (dietTags.contains("VEGETARIAN")) {
            parts.add("素食");
        }
        if (goalTags.contains(goal.name())) {
            parts.add("契合" + goal.getLabel());
        }
        if (parts.isEmpty()) {
            parts.add(goal == HealthGoal.SUGAR_CONTROL ? "低碳水优先" : "营养均衡");
        }
        parts.add(candidate.calories() + " kcal");
        parts.add(candidate.proteinGrams() + "g 蛋白");
        if (goal == HealthGoal.SUGAR_CONTROL) {
            parts.add(candidate.carbsGrams() + "g 碳水");
        }
        return new NutritionPlanDishDto(
                candidate.spu().getId(),
                candidate.title(),
                candidate.subtitle(),
                candidate.mainImage(),
                candidate.priceCents(),
                candidate.calories(),
                candidate.proteinGrams(),
                candidate.carbsGrams(),
                candidate.fatGrams(),
                candidate.spu().getDietTags(),
                candidate.spu().getGoalTags(),
                NutritionRules.splitCsv(candidate.spu().getAllergens()),
                String.join(" · ", parts)
        );
    }

    private String dayNote(CandidateSet candidateSet, List<Candidate> allowed,
                           HealthProfileDto profile) {
        if (candidateSet.candidates().isEmpty()) {
            return "店铺暂时没有适合作为午餐的在售商品。";
        }
        if (allowed.isEmpty()) {
            if (profile.configured() && !profile.allergens().isEmpty()) {
                return "当天菜品都包含你标注的过敏原（"
                        + String.join("、", profile.allergens()) + "），已全部排除。";
            }
            return "当天菜品不符合你的饮食偏好，已全部排除。";
        }
        if (candidateSet.fallback()) {
            return "当天菜单未发布或没有合适菜品，按店铺在售商品推荐；商家会按订阅备餐。";
        }
        return null;
    }

    private String planNote(HealthProfileDto profile,
                            HealthProfileService.Targets targets,
                            int mealCarbs) {
        if (!profile.configured()) {
            return "尚未填写健康档案，按通用午餐约 " + DEFAULT_MEAL_CALORIES
                    + " kcal / " + DEFAULT_MEAL_PROTEIN
                    + "g 蛋白估算；完善档案后会按身高体重和过敏原定制。";
        }
        return "已按健康档案定制：午餐参考 " + targets.mealCalories() + " kcal / "
                + targets.mealProtein() + "g 蛋白 / " + mealCarbs
                + "g 碳水；已严格过滤过敏原和饮食偏好。计划为推荐，实际供应以商家为准。";
    }

    private int carbTarget(HealthGoal goal, int mealCalories) {
        double ratio = switch (goal) {
            case FAT_LOSS -> 0.40;
            case BALANCED -> 0.50;
            case MUSCLE_GAIN -> 0.45;
            case SUGAR_CONTROL -> 0.35;
        };
        return (int) Math.round(mealCalories * ratio / 4.0);
    }

    private HealthGoal resolveGoal(String raw, HealthProfileDto profile) {
        if (raw != null && !raw.isBlank()) {
            try {
                return HealthGoal.valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                throw new BusinessException("健康目标不正确");
            }
        }
        if (profile.configured() && profile.goal() != null) {
            try {
                return HealthGoal.valueOf(profile.goal());
            } catch (IllegalArgumentException ex) {
                return HealthGoal.BALANCED;
            }
        }
        return HealthGoal.BALANCED;
    }

    private boolean isMeal(Spu spu, int calories) {
        if (calories < MIN_MEAL_CALORIES) {
            return false;
        }
        return !"饮品".equals(spu.getCategory().getName());
    }

    private long minPrice(Spu spu) {
        return spu.getSkus().stream()
                .filter(Sku::isActive)
                .mapToLong(Sku::getPriceCents)
                .min()
                .orElse(0L);
    }

    private Shop requireActiveShop(Long shopId) {
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "店铺不存在"));
        if (shop.getStatus() != ShopStatus.ACTIVE) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "店铺不存在");
        }
        return shop;
    }

    private record Candidate(Spu spu,
                             String title,
                             String subtitle,
                             String mainImage,
                             int calories,
                             int proteinGrams,
                             int carbsGrams,
                             int fatGrams,
                             long priceCents) {
    }

    private record CandidateSet(List<Candidate> candidates, boolean fallback) {
    }

    private record RankedCandidate(Candidate candidate, int score) {
    }
}
