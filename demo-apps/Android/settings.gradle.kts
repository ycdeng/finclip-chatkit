pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // 优先使用本地 Maven 仓库（~/.m2/repository）
        mavenLocal()
        google()
        mavenCentral()
        // GitHub Packages - finclip-chatkit (统一仓库，包含所有 SDK)
        maven {
            url = uri("https://maven.pkg.github.com/Geeksfino/finclip-chatkit")
            credentials {
                username = providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_USERNAME")
                password = providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN")
            }
        }
    }
}

rootProject.name = "ChatKitDemo"
include(":app")

val useLocalDependencies = providers.gradleProperty("useLocalDependencies")
    .map { it.toBoolean() }
    .orElse(true)

if (useLocalDependencies.get()) {
    // 包含本地子项目并进行依赖替换
    includeBuild("../../../chatkit-android") {
        dependencySubstitution {
            substitute(module("com.finclip:chatkit")).using(project(":chatkitsdk"))
        }
    }
    includeBuild("../../../ConvoUI-Android") {
        dependencySubstitution {
            substitute(module("com.finclip:convoui")).using(project(":convoui"))
        }
    }
    includeBuild("../../../convstore-android") {
        dependencySubstitution {
            substitute(module("com.finclip:convstore")).using(project(":convstorelib"))
        }
    }
    includeBuild("../../../neuronkit-android") {
        dependencySubstitution {
            substitute(module("com.finclip:neuronkit")).using(project(":neuronkit"))
        }
    }
    includeBuild("../../../finclip-sandbox/android") {
        dependencySubstitution {
            substitute(module("com.finclip:sandbox")).using(project(":SandboxSDK"))
        }
    }
    println("✅ 使用本地依赖（复合构建）")
} else {
    println("📦 使用在线依赖（GitHub Packages）")
}