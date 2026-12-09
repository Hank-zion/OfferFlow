package com.offerflow.api.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.offerflow.api.application.JobApplication;
import com.offerflow.api.application.JobApplicationService;
import com.offerflow.api.interview.Interview;
import com.offerflow.api.interview.InterviewRepository;
import com.offerflow.api.interview.InterviewResult;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Business-facing AI features. If no remote model is configured, every method returns a
 * deterministic local suggestion so the product stays usable without an API key.
 */
@Service
public class AiService {

    private static final Logger log = LoggerFactory.getLogger(AiService.class);
    private static final int MAX_QUESTIONS = 8;

    private static final String QUESTION_SYSTEM = """
            你是求职面试教练。根据用户提供的公司、岗位、备注和已有面试记录，生成可练习的面试准备内容。
            只输出严格 JSON，不要 Markdown 代码块：
            {"summary":"一句话说明准备重点","questions":[{"question":"问题","intent":"考察点"}],"tips":["建议"]}
            问题要具体、贴合岗位，不要泛泛而谈；生成 5 个问题和 3 条建议。
            """;

    private static final String REVIEW_SYSTEM = """
            你是求职复盘教练。根据用户的面试轮次、结果、问题和复盘内容，输出严格 JSON，不要 Markdown 代码块：
            {"summary":"总体评价","strengths":["做得好的地方"],"gaps":["需要改进的地方"],"nextActions":["下一步行动"]}
            评价要基于用户提供的事实，不要编造经历；每个数组 2-4 条。
            """;

    private static final String FOLLOW_UP_SYSTEM = """
            你是求职跟进助手。根据投递的公司、岗位、阶段、备注和提醒日期，给出一个具体的下一步行动。
            只输出严格 JSON，不要 Markdown 代码块：
            {"action":"下一步行动","dueInDays":3,"reason":"为什么现在做"}
            dueInDays 是建议在几天后完成，取 1-14 的整数。
            """;

    private final AiClient client;
    private final ObjectMapper objectMapper;
    private final JobApplicationService applications;
    private final InterviewRepository interviews;

    public AiService(AiClient client, ObjectMapper objectMapper, JobApplicationService applications,
                     InterviewRepository interviews) {
        this.client = client;
        this.objectMapper = objectMapper;
        this.applications = applications;
        this.interviews = interviews;
    }

    public AiResponses.InterviewQuestions interviewQuestions(Long userId, Long applicationId) {
        JobApplication application = applications.get(userId, applicationId);
        List<Interview> rounds = interviews.findByApplicationIdOrderByRoundNumberAsc(application.getId());

        if (client.enabled()) {
            try {
                String content = client.complete(QUESTION_SYSTEM, questionPrompt(application, rounds));
                return parseQuestions(application, content);
            } catch (Exception exception) {
                log.warn("AI interview-questions failed, using local fallback: {}",
                        exception.getClass().getSimpleName());
            }
        }
        return localQuestions(application, rounds);
    }

    public AiResponses.ReviewSummary reviewSummary(Long userId, Long applicationId) {
        JobApplication application = applications.get(userId, applicationId);
        List<Interview> rounds = interviews.findByApplicationIdOrderByRoundNumberAsc(application.getId());

        if (client.enabled() && !rounds.isEmpty()) {
            try {
                String content = client.complete(REVIEW_SYSTEM, reviewPrompt(application, rounds));
                return parseReview(application, content);
            } catch (Exception exception) {
                log.warn("AI review-summary failed, using local fallback: {}",
                        exception.getClass().getSimpleName());
            }
        }
        return localReview(application, rounds);
    }

    public AiResponses.FollowUpSuggestion followUpSuggestion(Long userId, Long applicationId) {
        JobApplication application = applications.get(userId, applicationId);
        if (client.enabled()) {
            try {
                String content = client.complete(FOLLOW_UP_SYSTEM, followUpPrompt(application));
                return parseFollowUp(content);
            } catch (Exception exception) {
                log.warn("AI follow-up suggestion failed, using local fallback: {}",
                        exception.getClass().getSimpleName());
            }
        }
        return localFollowUp(application);
    }

    private String questionPrompt(JobApplication application, List<Interview> rounds) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("公司：").append(application.getCompany()).append('\n');
        prompt.append("岗位：").append(application.getPosition()).append('\n');
        prompt.append("当前阶段：").append(application.getStatus().name()).append('\n');
        if (application.getCity() != null) prompt.append("城市：").append(application.getCity()).append('\n');
        if (application.getNote() != null && !application.getNote().isBlank()) {
            prompt.append("备注：").append(truncate(application.getNote(), 800)).append('\n');
        }
        if (!rounds.isEmpty()) {
            prompt.append("已有面试轮次：\n");
            for (Interview round : rounds) {
                prompt.append("- 第 ").append(round.getRoundNumber()).append(" 轮，结果 ")
                        .append(resultLabel(round.getResult())).append('\n');
            }
        }
        prompt.append("请生成面试准备问题。");
        return prompt.toString();
    }

    private String reviewPrompt(JobApplication application, List<Interview> rounds) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("公司：").append(application.getCompany()).append('\n');
        prompt.append("岗位：").append(application.getPosition()).append('\n');
        prompt.append("面试记录：\n");
        int included = 0;
        for (Interview round : rounds) {
            if (included++ >= 5) break;
            prompt.append("第 ").append(round.getRoundNumber()).append(" 轮；结果：")
                    .append(resultLabel(round.getResult())).append('\n');
            if (round.getQuestions() != null && !round.getQuestions().isBlank()) {
                prompt.append("问题：").append(truncate(round.getQuestions(), 1200)).append('\n');
            }
            if (round.getReflection() != null && !round.getReflection().isBlank()) {
                prompt.append("复盘：").append(truncate(round.getReflection(), 1200)).append('\n');
            }
        }
        prompt.append("请总结表现、优缺点和下一步行动。");
        return prompt.toString();
    }

    private String followUpPrompt(JobApplication application) {
        return "公司：" + application.getCompany()
                + "\n岗位：" + application.getPosition()
                + "\n当前阶段：" + application.getStatus().name()
                + "\n备注：" + (application.getNote() == null ? "" : truncate(application.getNote(), 800))
                + "\n提醒日期：" + (application.getNextActionAt() == null ? "未设置" : application.getNextActionAt())
                + "\n请给出下一步跟进建议。";
    }

    private AiResponses.InterviewQuestions parseQuestions(JobApplication application, String content)
            throws Exception {
        JsonNode root = readJson(content);
        List<AiResponses.AiQuestion> questions = new ArrayList<>();
        for (JsonNode node : root.path("questions")) {
            String question = node.path("question").asText("").trim();
            if (!question.isBlank()) {
                questions.add(new AiResponses.AiQuestion(question, node.path("intent").asText("").trim()));
            }
            if (questions.size() >= MAX_QUESTIONS) break;
        }
        if (questions.isEmpty()) throw new AiUnavailableException("AI returned no questions");

        List<String> tips = new ArrayList<>();
        for (JsonNode node : root.path("tips")) {
            String tip = node.asText("").trim();
            if (!tip.isBlank()) tips.add(tip);
        }
        String summary = root.path("summary").asText("").trim();
        if (summary.isBlank()) summary = "根据岗位和备注生成的面试准备问题。";
        return new AiResponses.InterviewQuestions(application.getCompany(), application.getPosition(),
                "ai", summary, questions, tips);
    }

    private AiResponses.ReviewSummary parseReview(JobApplication application, String content) throws Exception {
        JsonNode root = readJson(content);
        List<String> strengths = strings(root.path("strengths"));
        List<String> gaps = strings(root.path("gaps"));
        List<String> nextActions = strings(root.path("nextActions"));
        if (strengths.isEmpty() && gaps.isEmpty() && nextActions.isEmpty()) {
            throw new AiUnavailableException("AI returned an empty review");
        }
        String summary = root.path("summary").asText("").trim();
        if (summary.isBlank()) summary = "已根据面试记录生成复盘建议。";
        return new AiResponses.ReviewSummary(application.getCompany(), application.getPosition(),
                "ai", summary, strengths, gaps, nextActions);
    }

    private AiResponses.FollowUpSuggestion parseFollowUp(String content) throws Exception {
        JsonNode root = readJson(content);
        String action = root.path("action").asText("").trim();
        if (action.isBlank()) throw new AiUnavailableException("AI returned no follow-up action");
        int dueInDays = root.path("dueInDays").asInt(3);
        if (dueInDays < 1 || dueInDays > 14) dueInDays = 3;
        String reason = root.path("reason").asText("").trim();
        return new AiResponses.FollowUpSuggestion("ai", action, dueInDays, reason);
    }

    private AiResponses.InterviewQuestions localQuestions(JobApplication application, List<Interview> rounds) {
        String position = application.getPosition();
        String company = application.getCompany();
        List<AiResponses.AiQuestion> questions = new ArrayList<>(List.of(
                new AiResponses.AiQuestion("请用 2 分钟介绍一段与「" + position + "」最相关的项目经历。",
                        "考察岗位匹配度和表达结构"),
                new AiResponses.AiQuestion("如果你入职「" + company + "」负责「" + position + "」，会如何规划前 30 天？",
                        "考察业务理解和主动性"),
                new AiResponses.AiQuestion("讲一次你在项目或实习中遇到的最大困难，以及如何解决。",
                        "考察问题拆解和抗压能力"),
                new AiResponses.AiQuestion("你如何学习一项新技术？请举一个最近的例子。",
                        "考察学习能力"),
                new AiResponses.AiQuestion("你为什么选择这个岗位和这家公司？",
                        "考察动机和稳定性")
        ));
        if (application.getNote() != null && !application.getNote().isBlank()) {
            String note = application.getNote().trim();
            if (note.length() > 60) note = note.substring(0, 60) + "…";
            questions.add(new AiResponses.AiQuestion("你的备注提到「" + note + "」，请准备一个相关案例。",
                    "把备注中的准备重点转成可讲述的案例"));
        }
        if (!rounds.isEmpty()) {
            questions.add(0, new AiResponses.AiQuestion(
                    "上一轮面试后，你做了哪些改进？这次准备怎么做得更好？",
                    "考察复盘能力和成长"));
        }
        String summary = "基于岗位「" + position + "」、公司「" + company + "」"
                + (rounds.isEmpty() ? "和当前备注" : "及已有面试记录") + "生成本地准备建议。"
                + "配置在线模型后可获得更贴合岗位的追问。";
        List<String> tips = List.of(
                "用 STAR 结构回答，每个故事补充一个可量化的结果。",
                "准备 2 个反问，围绕团队目标、岗位职责和成长路径。",
                "把岗位 JD 中的关键词映射到自己的项目经历。",
                "面试结束后 24 小时内补全复盘，趁记忆还清晰。"
        );
        return new AiResponses.InterviewQuestions(company, position, "local", summary, questions, tips);
    }

    private AiResponses.ReviewSummary localReview(JobApplication application, List<Interview> rounds) {
        String company = application.getCompany();
        String position = application.getPosition();
        if (rounds.isEmpty()) {
            return new AiResponses.ReviewSummary(company, position, "local",
                    "还没有面试记录，先记录轮次、结果和面试问题，再生成复盘。",
                    List.of(), List.of("尚未记录面试内容"), List.of("新增一条面试复盘"));
        }

        long reflected = rounds.stream()
                .filter(round -> round.getReflection() != null && !round.getReflection().isBlank())
                .count();
        List<String> strengths = new ArrayList<>();
        strengths.add("已经在系统中记录了 " + rounds.size() + " 轮面试，信息集中可追溯。");
        if (reflected > 0) strengths.add("有 " + reflected + " 轮写了复盘，具备持续改进的基础。");

        List<String> gaps = new ArrayList<>();
        gaps.add("检查回答是否有具体结果和量化数据，避免只描述过程。");
        gaps.add("把本轮被问到的问题补充成题库，下一次面试前做一次模拟回答。");
        if (reflected == 0) gaps.add("本轮还没有写复盘，建议补上面试问题和改进点。");

        List<String> nextActions = List.of(
                "把本轮问题整理进“面试问题”字段，标注自己的回答思路。",
                "用 STAR 重写一个与「" + position + "」最相关的项目故事。",
                "下次面试前准备 2 个关于团队和岗位的反问。"
        );
        return new AiResponses.ReviewSummary(company, position, "local",
                "「" + company + "」的 " + position + " 已记录 " + rounds.size()
                        + " 轮面试。以下是本地规则生成的复盘提示，配置在线模型后可获得更具体的分析。",
                strengths, gaps, nextActions);
    }

    private AiResponses.FollowUpSuggestion localFollowUp(JobApplication application) {
        return switch (application.getStatus()) {
            case SAVED -> new AiResponses.FollowUpSuggestion("local", "完成投递并记录投递日期", 1,
                    "记录还在待投递阶段，先完成投递才能开始跟进。");
            case APPLIED -> new AiResponses.FollowUpSuggestion("local", "跟进 HR，确认简历是否进入筛选", 3,
                    "已投递一段时间后，一次礼貌的进度确认能提高响应率。");
            case WRITTEN_TEST -> new AiResponses.FollowUpSuggestion("local", "确认笔试结果并准备下一轮", 2,
                    "笔试后及时跟进结果，同时准备可能的面试。");
            case INTERVIEWING -> new AiResponses.FollowUpSuggestion("local", "准备下一轮面试并复盘上一轮", 1,
                    "面试阶段最重要的是把上一轮的问题转成下一轮的准备清单。");
            case OFFER -> new AiResponses.FollowUpSuggestion("local", "确认 Offer 回复截止时间和入职材料", 1,
                    "Offer 阶段有明确时限，优先确认截止日期和材料清单。");
            case REJECTED -> new AiResponses.FollowUpSuggestion("local", "归档记录并总结可复用的经验", 7,
                    "这段流程已经结束，把问题和改进点沉淀下来即可。");
        };
    }

    private JsonNode readJson(String content) throws Exception {
        String text = content == null ? "" : content.trim();
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) throw new AiUnavailableException("AI returned non-JSON content");
        return objectMapper.readTree(text.substring(start, end + 1));
    }

    private List<String> strings(JsonNode node) {
        List<String> values = new ArrayList<>();
        for (JsonNode item : node) {
            String value = item.asText("").trim();
            if (!value.isBlank()) values.add(value);
        }
        return values;
    }

    private String resultLabel(InterviewResult result) {
        return switch (result) {
            case PASSED -> "通过";
            case FAILED -> "未通过";
            default -> "待定";
        };
    }

    private String truncate(String value, int max) {
        if (value == null) return "";
        String trimmed = value.trim();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max) + "…";
    }
}
