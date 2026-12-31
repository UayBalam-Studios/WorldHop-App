package com.uaybalam.worldhop.core.itinerary

import com.uaybalam.worldhop.core.config.ItineraryConfig
import com.uaybalam.worldhop.core.destination.array
import com.uaybalam.worldhop.core.destination.int
import com.uaybalam.worldhop.core.destination.obj
import com.uaybalam.worldhop.core.destination.string
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.Locale

data class TemplateMessage(val role: String, val text: String, val format: String?)

data class PromptTemplate(
    val name: String,
    val version: Int?,
    val type: String?,
    val messages: List<TemplateMessage>,
    val provider: String?,
    val model: String?,
    val maxTokens: Int?,
    val effort: String?,
)

data class PlanPrompt(
    val model: String,
    val maxTokens: Int,
    val effort: String,
    val system: String,
    val messages: List<PromptMessage>,
    val promptVersion: Int?,
    val substitutedFrom: String? = null,
)

data class PromptMessage(val role: String, val text: String)

class PromptRefused(val detail: String) : IllegalArgumentException(detail)

object PromptLayerTemplates {
    private val json = Json { ignoreUnknownKeys = true }
    private val F_STRING_TOKEN = Regex("""\{\{|\}\}|\{([A-Za-z_][A-Za-z0-9_]*)\}""")
    private val JINJA_VARIABLE = Regex("""\{\{\s*([A-Za-z_][A-Za-z0-9_]*)\s*\}\}""")
    private val JINJA_STATEMENT = Regex("""\{[%#]""")

    fun parse(body: String, name: String): PromptTemplate {
        val root =
            runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
                ?: throw IllegalArgumentException("not a JSON object")
        val template = root.obj(PROMPT_TEMPLATE) ?: throw PromptRefused(DETAIL_NO_TEMPLATE)
        val model = root.obj(METADATA)?.obj(MODEL)
        val parameters = model?.obj(PARAMETERS)
        val defaultFormat = template.string(TEMPLATE_FORMAT)
        return PromptTemplate(
            name = root.string(PROMPT_NAME) ?: name,
            version = root.int(VERSION),
            type = template.string(TYPE),
            messages = template.array(MESSAGES).map { message(it, defaultFormat) },
            provider = model?.string(PROVIDER),
            model = model?.string(NAME),
            maxTokens = parameters?.int(MAX_TOKENS),
            effort = parameters?.string(EFFORT) ?: parameters?.obj(OUTPUT_CONFIG)?.string(EFFORT),
        )
    }

    fun prepare(template: PromptTemplate, facts: PlanFacts): PlanPrompt {
        if (template.type != null && template.type != CHAT) throw PromptRefused(DETAIL_TYPE)
        if (template.provider != null && template.provider != ItineraryConfig.PROMPTLAYER_PROVIDER) throw PromptRefused(DETAIL_PROVIDER)
        val named = template.model?.takeIf { it.isNotBlank() }
        val model = named?.takeIf { it in ItineraryConfig.ALLOWED_MODELS } ?: ItineraryConfig.DEFAULT_MODEL
        val effort = template.effort?.lowercase(Locale.ROOT) ?: ItineraryConfig.DEFAULT_EFFORT
        if (effort !in ItineraryConfig.EFFORTS) throw PromptRefused(DETAIL_EFFORT)
        val maxTokens =
            (template.maxTokens ?: ItineraryConfig.DEFAULT_MAX_TOKENS).coerceIn(ItineraryConfig.MIN_MAX_TOKENS, ItineraryConfig.MAX_MAX_TOKENS)
        val variables = facts.variables()
        val system = mutableListOf<String>()
        val turns = mutableListOf<PromptMessage>()
        for (message in template.messages) {
            val text = render(message.text, message.format, variables).trim()
            when (message.role) {
                SYSTEM -> system += text
                USER, ASSISTANT -> if (text.isNotEmpty()) turns += PromptMessage(message.role, text)
                else -> throw PromptRefused(DETAIL_ROLE)
            }
        }
        val systemText = system.filter { it.isNotEmpty() }.joinToString(PARAGRAPH)
        if (systemText.isEmpty()) throw PromptRefused(DETAIL_NO_SYSTEM)
        if (turns.lastOrNull()?.role == ASSISTANT) throw PromptRefused(DETAIL_PREFILL)
        val messages = turns.ifEmpty { listOf(PromptMessage(USER, facts.factsJson())) }
        return PlanPrompt(model, maxTokens, effort, systemText, messages, template.version, substitutedFrom = named?.takeIf { it != model })
    }

    fun render(text: String, format: String?, variables: Map<String, String>): String =
        when (format ?: F_STRING) {
            F_STRING -> F_STRING_TOKEN.replace(text) { match ->
                when (match.value) {
                    "{{" -> "{"
                    "}}" -> "}"
                    else -> lookUp(match.groupValues[1], variables)
                }
            }
            JINJA2 -> {
                if (JINJA_STATEMENT.containsMatchIn(text) || JINJA_VARIABLE_START in JINJA_VARIABLE.replace(text, "")) {
                    throw PromptRefused(DETAIL_JINJA)
                }
                JINJA_VARIABLE.replace(text) { match -> lookUp(match.groupValues[1], variables) }
            }
            else -> throw PromptRefused(DETAIL_FORMAT)
        }

    private fun lookUp(name: String, variables: Map<String, String>): String =
        variables[name] ?: throw PromptRefused(DETAIL_VARIABLE + name)

    private fun message(element: JsonElement, defaultFormat: String?): TemplateMessage {
        val message = element as? JsonObject ?: throw PromptRefused(DETAIL_MESSAGE)
        val role = message.string(ROLE) ?: throw PromptRefused(DETAIL_ROLE)
        val text =
            when (val content = message[CONTENT]) {
                is JsonPrimitive -> content.takeIf { it.isString }?.content
                is JsonArray -> content.map(::textOf).joinToString(LINE)
                else -> null
            } ?: throw PromptRefused(DETAIL_CONTENT)
        return TemplateMessage(role, text, message.string(TEMPLATE_FORMAT) ?: defaultFormat)
    }

    private fun textOf(block: JsonElement): String {
        val part = block as? JsonObject ?: throw PromptRefused(DETAIL_CONTENT)
        if (part.string(TYPE) != TEXT) throw PromptRefused(DETAIL_CONTENT)
        return part.string(TEXT) ?: throw PromptRefused(DETAIL_CONTENT)
    }

    private const val PROVIDER = "provider"
    private const val PROMPT_NAME = "prompt_name"
    private const val PROMPT_TEMPLATE = "prompt_template"
    private const val METADATA = "metadata"
    private const val MODEL = "model"
    private const val NAME = "name"
    private const val PARAMETERS = "parameters"
    private const val MAX_TOKENS = "max_tokens"
    private const val EFFORT = "effort"
    private const val OUTPUT_CONFIG = "output_config"
    private const val VERSION = "version"
    private const val TYPE = "type"
    private const val MESSAGES = "messages"
    private const val ROLE = "role"
    private const val CONTENT = "content"
    private const val TEXT = "text"
    private const val TEMPLATE_FORMAT = "template_format"

    private const val CHAT = "chat"
    private const val SYSTEM = "system"
    private const val USER = "user"
    private const val ASSISTANT = "assistant"
    private const val F_STRING = "f-string"
    private const val JINJA2 = "jinja2"
    private const val JINJA_VARIABLE_START = "{{"
    private const val PARAGRAPH = "\n\n"
    private const val LINE = "\n"

    private const val DETAIL_NO_TEMPLATE = "no_template"
    private const val DETAIL_TYPE = "type"
    private const val DETAIL_PROVIDER = "provider"
    private const val DETAIL_EFFORT = "effort"
    private const val DETAIL_ROLE = "role"
    private const val DETAIL_MESSAGE = "message"
    private const val DETAIL_CONTENT = "content"
    private const val DETAIL_NO_SYSTEM = "no_system"
    private const val DETAIL_PREFILL = "prefill"
    private const val DETAIL_FORMAT = "format"
    private const val DETAIL_JINJA = "jinja"
    private const val DETAIL_VARIABLE = "variable:"
}
