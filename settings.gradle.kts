rootProject.name = "stream-server"

include(
    "bootstrap",
    "api:common-api",
    "api:admin-api",
    "api:app-api",
    "api:ai-api",
    "core:common",
    "core:domain:event",
    "core:domain:file",
    "core:domain:internal",
    "core:domain:welfare",
    "core:domain:auth",
    "core:domain:member",
    "gateway:auth",
    "gateway:logging",
    "gateway:ratelimit",
    "infrastructure:db",
    "infrastructure:client",
    "infrastructure:outbox",
    "infrastructure:redis",
)
