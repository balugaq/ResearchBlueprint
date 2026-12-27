plugins {
    java
    alias(libs.plugins.shadow)
    alias(libs.plugins.run.paper)
}

group = "com.balugaq.rb"
version = providers.gradleProperty("version").get()

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://hub.spigotmc.org/nexus/content/repositories/snapshots/")
    maven("https://jitpack.io")
}

dependencies {
    // 服务端 / 前置插件提供
    compileOnly(libs.spigot.api)
    compileOnly(libs.slimefun4)
    compileOnly(libs.bstats.bukkit)

    compileOnly(libs.findbugs.annotations) {
        exclude("net.jcip", "jcip-annotations")
        exclude("com.google.code.findbugs", "jsr305")
    }
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)

    // 原 pom 为 compile 作用域，随产物打包（shadow minimize 只保留用到的类）
    implementation(libs.jetbrains.annotations)
}

tasks.withType<JavaExec>().configureEach {
    systemProperty("file.encoding", "UTF-8")
    systemProperty("sun.stdout.encoding", "UTF-8")
    systemProperty("sun.stderr.encoding", "UTF-8")
}

tasks {
    compileJava {
        options.encoding = "UTF-8"
        options.release = 21
    }

    processResources {
        filteringCharset = "UTF-8"
        filesMatching("plugin.yml") {
            expand("version" to project.version.toString())
        }
    }

    shadowJar {
        archiveBaseName.set("ResearchBlueprint")
        archiveVersion.set(project.version.toString())
        archiveClassifier.set("")

        minimize()

        // 原 pom shade 重定位：net.wesjd.anvilgui → com.balugaq.jeg.libraries.anvilgui
        relocate("net.wesjd.anvilgui", "com.balugaq.jeg.libraries.anvilgui")

        exclude("META-INF/*")
        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
        mergeServiceFiles()
    }

    build {
        dependsOn(shadowJar)
    }

    runServer {
        dependsOn(shadowJar)
        runDirectory.set(file(providers.gradleProperty("server.run.dir").orElse("run")))

        doFirst {
            val runDir = runDirectory.get().asFile
            runDir.resolve("eula.txt").writeText("eula=true")
            val plugins = runDir.resolve("plugins")
            plugins.mkdirs()
            copy {
                from(projectDir.resolve("build/libs")) {
                    include("ResearchBlueprint-${version}.jar")
                }
                into(plugins)
            }
        }

        minecraftVersion("1.20.1")
    }
}

defaultTasks("clean", "build")
