import io.github.keiyoushi.gradle.api.ContentWarning

plugins {
    alias(kei.plugins.extension)
}

keiyoushi {
    name = "Novels BR"
    versionCode = 4
    contentWarning = ContentWarning.MIXED

    source {
        lang = "pt-BR"
        baseUrl = "https://novels-br.com"
    }

    deeplink {
        path("/novels/..*")
    }
}
