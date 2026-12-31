package com.uaybalam.worldhop.core.config

import com.uaybalam.worldhop.core.keys.ApiKind

object ApiKeyConfig {
    const val SERPAPI_ACCOUNT_URL = "https://serpapi.com/account.json"

    const val ANTHROPIC_MODELS_URL = "https://api.anthropic.com/v1/models?limit=1"

    const val CONNECT_TIMEOUT_MS = 10_000
    const val READ_TIMEOUT_MS = 15_000

    const val MIN_LENGTH = 20
    const val MAX_LENGTH = 200

    const val ANTHROPIC_PREFIX = "sk-ant-"

    const val SERPAPI_KEY_PAGE = "https://serpapi.com/manage-api-key"
    const val ANTHROPIC_KEY_PAGE = "https://platform.claude.com/settings/keys"

    const val KEYSTORE_ALIAS = "worldhop_api_keys_v1"
    const val KEY_BITS = 256
    const val GCM_TAG_BITS = 128
    const val BLOB_VERSION = "v1"

    const val PREFS_NAME = "globehop_keys"

    const val SHOWN_CHARS = 4

    val LIVE_NEEDS = setOf(ApiKind.SERPAPI, ApiKind.ANTHROPIC)
}
