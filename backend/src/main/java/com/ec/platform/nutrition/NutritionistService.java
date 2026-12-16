package com.ec.platform.nutrition;

import com.ec.platform.ai.AiTextService;
import com.ec.platform.catalog.Spu;
import com.ec.platform.catalog.SpuRepository;
import com.ec.platform.health.HealthProfileDto;
import com.ec.platform.health.HealthProfileService;
import com.ec.platform.menu.DailyMenuDto;
import com.ec.platform.menu.DailyMenuItemDto;
import com.ec.platform.menu.DailyMenuService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class NutritionistService {

    private static final String DISCLAIMER =
            "营养建议由系统算法生成（接入 AI 时由模型润色），仅供日常膳食参考，不构成医疗建议；"
                    + "如有过敏史，请以商家实际配料为准。";
    private static final String SYSTEM_PROMPT =
            "你是一名轻食店的膳食营养顾问。你只能使用给定的菜单与营养数据作答，不编造菜品、成分或热量；"
                    + "不做疾病诊断或治疗建议；回答简洁、可执行，使用简体中文，不使用 Markdown。";
    private static final int DEFAULT_MEAL_CALORIES = 600;
    private static final int DEFAULT_MEAL_PROTEIN = 25;
    private static final int MAX_ITEMS = 3;
    private static final double CALORIE_TOLERANCE = 1.2;

    private final HealthProfileService healthProfileService;
    private final DailyMenuService dailyMenuService;
    private final SpuRepository spuRepository;
    private final AiTextService aiTextService;
    private final TransactionTemplate readOnlyTx;

    public NutritionistService(HealthProfileService healthProfileService,
                               DailyMenuService dailyMenuService,
                               SpuRepository spuRepository,
                               AiTextService aiTextService,
                               PlatformTransactionManager transactionManager) {
        this.healthProfileService = healthProfileService;
        this.dailyMenuService = dailyMenuService;
        this.spuRepository = spuRepository;
        this.aiTextService = aiTextService;
        this.readOnlyTx = new TransactionTemplate(transactionManager);
        this.readOnlyTx.setReadOnly(true);
    }

    public NutritionistRecommendationDto recommend(NutritionistRequest request) {
        RecommendContext ctx = readOnlyTx.execute(status -> loadRecommendContext(request));
        if (ctx.immediateResult() != null) {
            return ctx.immediateResult();
        }
        AiTextService.AiTextResult ai = aiTextService.generate(SYSTEM_PROMPT, ctx.prompt(), ctx.fallback());

        return new NutritionistRecommendationDto(
                ctx.profileConfigured(),
                ctx.healthSummary(),
                ctx.menuDate(),
                true,
                ctx.targetCalories(),
                ctx.targetProtein(),
                ctx.items(),
                ctx.totalCalories(),
                ctx.totalProtein(),
                ai.text(),
                ai.generated(),
                DISCLAIMER
        );
    }

    private RecommendContext loadRecommendContext(NutritionistRequest request) {
        HealthProfileDto profile = healthProfileService.getProfile();
        DailyMenuDto menu = dailyMenuService.publicMenu(request.shopId(), null);
        int targetCalories = profile.configured() && profile.mealCalorieTarget() != null
                ? profile.mealCalorieTarget() : DEFAULT_MEAL_CALORIES;
        int targetProtein = profile.configured() && profile.mealProteinTargetGrams() != null
                ? profile.mealProteinTargetGrams() : DEFAULT_MEAL_PROTEIN;
        String healthSummary = healthSummary(profile);

        if (!menu.published() || menu.items().isEmpty()) {
            return RecommendContext.immediate(result(profile, healthSummary, menu, targetCalories, targetProtein,
                    List.of(), "今天这家店还没有发布菜单，先看看全部商品吧。", false));
        }

        Map<Long, Spu> spuById = spuRepository.findAllById(
                        menu.items().stream().map(DailyMenuItemDto::spuId).toList())
                .stream().collect(Collectors.toMap(Spu::getId, Function.identity()));

        List<Candidate> available = new ArrayList<>();
        for (DailyMenuItemDto item : menu.items()) {
            Spu spu = spuById.get(item.spuId());
            if (spu == null || item.soldOut()) {
                continue;
            }
            available.add(new Candidate(item, spu));
        }
        if (available.isEmpty()) {
            return RecommendContext.immediate(result(profile, healthSummary, menu, targetCalories, targetProtein,
                    List.of(), "今日菜单的可售菜品已经卖完了，可以过一会儿再来看看。", false));
        }

        List<Candidate> allowed = available.stream()
                .filter(candidate -> allowed(candidate, profile))
                .toList();
        if (allowed.isEmpty()) {
            String reason = profile.configured() && !profile.allergens().isEmpty()
                    ? "今日菜单中没有完全避开你标注过敏原（" + String.join("、", profile.allergens()) + "）的菜品"
                    : "今日菜单中没有符合你饮食偏好的菜品";
            return RecommendContext.immediate(result(profile, healthSummary, menu, targetCalories, targetProtein,
                    List.of(), reason + "，建议联系商家确认实际配料后再下单。", false));
        }

        List<Candidate> ranked = new ArrayList<>(allowed);
        ranked.sort(Comparator
                .comparingInt((Candidate candidate) -> score(candidate, profile)).reversed()
                .thenComparing(Comparator.comparingInt(
                        (Candidate candidate) -> candidate.item().proteinGrams()).reversed()));

        List<Candidate> chosen = choose(ranked, targetCalories);
        int totalCalories = chosen.stream().mapToInt(candidate -> candidate.item().calories()).sum();
        int totalProtein = chosen.stream().mapToInt(candidate -> candidate.item().proteinGrams()).sum();
        List<NutritionSuggestionItemDto> items = chosen.stream()
                .map(candidate -> new NutritionSuggestionItemDto(
                        candidate.item().spuId(),
                        candidate.item().title(),
                        candidate.item().mainImage(),
                        candidate.item().priceCents(),
                        candidate.item().defaultSkuId(),
                        candidate.item().calories(),
                        candidate.item().proteinGrams(),
                        reason(candidate, profile),
                        candidate.item().remaining()))
                .toList();

        String fallback = fallback(profile, healthSummary, chosen, totalCalories, totalProtein);
        String prompt = prompt(profile, healthSummary, allowed, chosen, request.question());
        return new RecommendContext(
                null,
                profile.configured(),
                healthSummary,
                menu.date(),
                targetCalories,
                targetProtein,
                items,
                totalCalories,
                totalProtein,
                prompt,
                fallback
        );
    }

    private record RecommendContext(
            NutritionistRecommendationDto immediateResult,
            boolean profileConfigured,
            String healthSummary,
            java.time.LocalDate menuDate,
            int targetCalories,
            int targetProtein,
            List<NutritionSuggestionItemDto> items,
            int totalCalories,
            int totalProtein,
            String prompt,
            String fallback
    ) {
        private static RecommendContext immediate(NutritionistRecommendationDto result) {
            return new RecommendContext(result, false, null, null, 0, 0, List.of(), 0, 0, null, null);
        }
    }

    private NutritionistRecommendationDto result(HealthProfileDto profile, String healthSummary,
                                                 DailyMenuDto menu, int targetCalories,
                                                 int targetProtein, List<NutritionSuggestionItemDto> items,
                                                 String summary, boolean aiGenerated) {
        int totalCalories = items.stream().mapToInt(NutritionSuggestionItemDto::calories).sum();
        int totalProtein = items.stream().mapToInt(NutritionSuggestionItemDto::proteinGrams).sum();
        return new NutritionistRecommendationDto(
                profile.configured(),
                healthSummary,
                menu.date(),
                menu.published(),
                targetCalories,
                targetProtein,
                items,
                totalCalories,
                totalProtein,
                summary,
                aiGenerated,
                DISCLAIMER
        );
    }

    private boolean allowed(Candidate candidate, HealthProfileDto profile) {
        if (!profile.configured()) {
            return true;
        }
        return NutritionRules.allowed(candidate.spu(), profile.allergens(), profile.dietTags());
    }

    private int score(Candidate candidate, HealthProfileDto profile) {
        int score = 0;
        DailyMenuItemDto item = candidate.item();
        List<String> dietTags = splitCsv(candidate.spu().getDietTags());
        if (profile.configured()) {
            if (splitCsv(candidate.spu().getGoalTags()).contains(profile.goal())) {
                score += 20;
            }
            if ("FAT_LOSS".equals(profile.goal()) && item.calories() <= 420) {
                score += 4;
            }
            if ("MUSCLE_GAIN".equals(profile.goal()) && item.proteinGrams() >= 25) {
                score += 5;
            }
            if ("SUGAR_CONTROL".equals(profile.goal()) && candidate.spu().getCarbsGrams() <= 40) {
                score += 5;
            }
            if (profile.dietTags().contains("HIGH_PROTEIN") && dietTags.contains("HIGH_PROTEIN")) {
                score += 6;
            }
            if (profile.dietTags().contains("LOW_CALORIE") && dietTags.contains("LOW_CALORIE")) {
                score += 5;
            }
            if (profile.dietTags().contains("VEGETARIAN") && dietTags.contains("VEGETARIAN")) {
                score += 4;
            }
        }
        score += (int) Math.round(item.proteinGrams() * 100.0 / Math.max(item.calories(), 1));
        return score;
    }

    private List<Candidate> choose(List<Candidate> ranked, int targetCalories) {
        List<Candidate> chosen = new ArrayList<>();
        int totalCalories = 0;
        for (Candidate candidate : ranked) {
            if (chosen.size() >= MAX_ITEMS) {
                break;
            }
            int calories = candidate.item().calories();
            if (!chosen.isEmpty() && totalCalories + calories > targetCalories * CALORIE_TOLERANCE) {
                continue;
            }
            chosen.add(candidate);
            totalCalories += calories;
            if (totalCalories >= targetCalories) {
                break;
            }
        }
        if (chosen.isEmpty()) {
            chosen.add(ranked.get(0));
        }
        return chosen;
    }

    private String reason(Candidate candidate, HealthProfileDto profile) {
        List<String> parts = new ArrayList<>();
        List<String> dietTags = splitCsv(candidate.spu().getDietTags());
        if (dietTags.contains("HIGH_PROTEIN")) {
            parts.add("高蛋白");
        } else if (dietTags.contains("VEGETARIAN")) {
            parts.add("素食");
        } else if (dietTags.contains("LOW_CALORIE")) {
            parts.add("低卡");
        }
        if (profile.configured()
                && splitCsv(candidate.spu().getGoalTags()).contains(profile.goal())) {
            parts.add("契合" + profile.goalLabel() + "目标");
        }
        parts.add(candidate.item().calories() + " kcal · "
                + candidate.item().proteinGrams() + " g 蛋白");
        return String.join(" · ", parts);
    }

    private String healthSummary(HealthProfileDto profile) {
        if (!profile.configured()) {
            return "尚未填写健康档案 · 按通用午餐估算";
        }
        return String.format(Locale.ROOT,
                "BMI %.1f（%s） · %s · 午餐参考 %d kcal / %d g 蛋白",
                profile.bmi(), profile.bmiLabel(), profile.goalLabel(),
                profile.mealCalorieTarget(), profile.mealProteinTargetGrams());
    }

    private String fallback(HealthProfileDto profile, String healthSummary, List<Candidate> chosen,
                            int totalCalories, int totalProtein) {
        StringBuilder text = new StringBuilder();
        if (profile.configured()) {
            text.append("按你的健康档案：").append(healthSummary).append("，今天推荐");
        } else {
            text.append("你还没有填写健康档案，先按通用午餐（约 ")
                    .append(DEFAULT_MEAL_CALORIES).append(" kcal / ")
                    .append(DEFAULT_MEAL_PROTEIN).append(" g 蛋白）为你挑选");
        }
        text.append(chosen.stream().map(candidate -> "「" + candidate.item().title() + "」")
                .collect(Collectors.joining("、")));
        text.append("，合计约 ").append(totalCalories).append(" kcal / ")
                .append(totalProtein).append(" g 蛋白。");
        if (profile.configured() && !profile.allergens().isEmpty()) {
            text.append("已避开你标注的过敏原：")
                    .append(String.join("、", profile.allergens())).append("。");
        }
        if (!profile.configured()) {
            text.append("填写健康档案后，推荐会更贴合你的目标。");
        }
        return text.toString();
    }

    private String prompt(HealthProfileDto profile, String healthSummary,
                          List<Candidate> allowed, List<Candidate> chosen, String question) {
        String profileText;
        if (profile.configured()) {
            profileText = String.format(Locale.ROOT,
                    "身高 %d cm，体重 %.1f kg，%s，目标 %s；过敏原：%s；饮食偏好：%s",
                    profile.heightCm(), profile.weightKg(), healthSummary, profile.goalLabel(),
                    profile.allergens().isEmpty() ? "无" : String.join("、", profile.allergens()),
                    profile.dietTags().isEmpty() ? "无" : String.join("、", profile.dietTags()));
        } else {
            profileText = "未填写健康档案，按通用成人午餐估算（约 "
                    + DEFAULT_MEAL_CALORIES + " kcal / " + DEFAULT_MEAL_PROTEIN + " g 蛋白）";
        }
        String menuText = allowed.stream().limit(8)
                .map(candidate -> "「" + candidate.item().title() + "」"
                        + candidate.item().calories() + " kcal、"
                        + candidate.item().proteinGrams() + " g 蛋白"
                        + (candidate.spu().getDietTags() == null ? ""
                        : "，标签 " + candidate.spu().getDietTags()))
                .collect(Collectors.joining("；"));
        String chosenText = chosen.stream().map(candidate -> "「" + candidate.item().title() + "」")
                .collect(Collectors.joining("、"));
        String ask = question == null || question.isBlank()
                ? "请为我安排今天午餐" : question.trim();
        return "顾客健康档案：" + profileText + "\n"
                + "今日可售菜单：" + menuText + "\n"
                + "规则已挑选：" + chosenText + "\n"
                + "顾客问题：" + ask + "\n"
                + "请用不超过 160 字中文给出午餐搭配建议：先给结论，再说明 1—2 个选择理由；"
                + "只能推荐上面列出的菜品，不要编造营养数据，不做疾病诊断，不使用 Markdown。";
    }

    private List<String> splitCsv(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(tag -> !tag.isEmpty())
                .toList();
    }

    private record Candidate(DailyMenuItemDto item, Spu spu) {
    }
}
