package com.tql.store.operation.content.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tql.store.operation.content.model.AiStoryboardScriptsView;
import com.tql.store.operation.content.model.AiTextView;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

@Service
public class ContentAiService {
    private final RestClient ollamaClient;
    private final ObjectMapper objectMapper;
    private final String model;

    public ContentAiService(
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper,
            @Value("${content.ai.ollama-base-url:http://127.0.0.1:11434}") String baseUrl,
            @Value("${content.ai.model:qwen3:8b}") String model) {
        this.ollamaClient = restClientBuilder.baseUrl(baseUrl).build();
        this.objectMapper = objectMapper;
        this.model = model;
    }

    public AiTextView generateVideoDescription(String naturalLanguagePrompt) {
        String prompt = """
                你是一名资深商业短视频策划。请将用户的自然语言需求改写为一段专业、可商用的视频内容描述。
                要求：只能整理和专业化用户明确提供的信息，不得新增任何用户未提供的价格、功效、成分、优惠、承诺或事实；
                信息不足时使用中性表达，不自行补充卖点；包含主题、目标受众、内容结构、表达风格和行动引导；
                使用简洁连贯的中文，直接输出最终描述，不要标题、解释、Markdown或引号，控制在300字以内。

                用户需求：%s
                """.formatted(naturalLanguagePrompt.trim());
        return new AiTextView(generate(prompt, false).trim());
    }

    public AiStoryboardScriptsView generateStoryboardScripts(String description, int count) {
        String prompt = """
                你是一名专业商业短视频编剧。请根据视频内容描述，为%d个连续分镜分别生成自然、专业、可直接口播的中文台词。
                每条台词不超过80字，分镜之间要有清晰的开场、内容展开和收尾行动引导；
                只能使用描述中明确出现的信息，不得新增价格、功效、成分、优惠、承诺或其他事实。
                只输出严格JSON，格式为 {"scripts":["台词1","台词2"]}，数组必须正好包含%d项，不要输出其他内容。

                视频内容描述：%s
                """.formatted(count, count, description.trim());
        String generated = generate(prompt, true);
        try {
            JsonNode root = objectMapper.readTree(generated);
            JsonNode scriptsNode = root.path("scripts");
            if (!scriptsNode.isArray() || scriptsNode.size() != count) throw new IllegalStateException("AI返回的分镜数量不正确");
            List<String> scripts = IntStream.range(0, count)
                    .mapToObj(index -> scriptsNode.get(index).asText().trim())
                    .toList();
            if (scripts.stream().anyMatch(String::isBlank)) throw new IllegalStateException("AI返回了空分镜台词");
            return new AiStoryboardScriptsView(scripts);
        } catch (Exception exception) {
            throw new IllegalStateException("AI分镜台词解析失败，请重试", exception);
        }
    }

    public AiTextView generateShootingRequirement(String description) {
        String prompt = """
                You are a professional commercial short-video director.
                Based strictly on the provided video content description, create a practical shooting requirement in Chinese.
                Do not invent prices, effects, ingredients, promotions, promises, or facts absent from the description.
                Output exactly four numbered Chinese sections, one section per line, using this structure:
                1、拍摄规格：recommended duration, aspect ratio, resolution, and overall visual tone.
                2、画面与场景：scenes, lighting, camera composition and movement, and product presentation.
                3、出镜与表达：on-camera presentation, spoken delivery, pacing, emotion, and sound recording.
                4、后期与合规：editing rhythm, subtitles and music, call to action, and compliance precautions.
                Each section must be concise, actionable, and self-contained. Do not use Markdown bullets, headings,
                explanations, or additional paragraphs. Keep the complete result within 500 Chinese characters.
                Video content description: %s
                """.formatted(description.trim());
        return new AiTextView(generate(prompt, false).trim());
    }

    private String generate(String prompt, boolean jsonFormat) {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("model", model);
        body.put("prompt", prompt);
        body.put("stream", false);
        body.put("think", false);
        body.put("options", Map.of("temperature", 0.4));
        if (jsonFormat) body.put("format", "json");
        try {
            OllamaGenerateResponse response = ollamaClient.post()
                    .uri("/api/generate")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(OllamaGenerateResponse.class);
            if (response == null || response.response() == null || response.response().isBlank()) {
                throw new IllegalStateException("本地AI模型未返回内容");
            }
            return response.response();
        } catch (Exception exception) {
            throw new IllegalStateException("本地AI模型调用失败，请确认Ollama和模型已启动", exception);
        }
    }

    private record OllamaGenerateResponse(String response) {
    }
}
