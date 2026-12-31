# Third-party code review and credits

| Upstream | License | Reused here |
| --- | --- | --- |
| [ControlF – SearchQuery](https://github.com/ItMeCasey/ControlF/blob/7f24640ff657360da6703e64c6aebb781950668e/core/src/main/java/com/itmecasey/controlf/core/search/SearchQuery.java) | [MIT](https://github.com/ItMeCasey/ControlF/blob/7f24640ff657360da6703e64c6aebb781950668e/LICENSE) | `ModuleQuery` adapts the locale-independent parser and prefix dispatch to module metadata (`@category`, `#enabled`, `#disabled`, `#new`). No item scanning, compatibility bridge, or search requests were copied. |
| [Fabric API – KeyMappingContextTest (26.3)](https://github.com/FabricMC/fabric-api/blob/d70742fc2078992e3848a3a4263267896c09a4a0/fabric-key-mapping-api-v1/src/testmodClient/java/net/fabricmc/fabric/test/client/keymapping/KeyMappingContextTest.java) | [Apache-2.0](https://github.com/FabricMC/fabric-api/blob/d70742fc2078992e3848a3a4263267896c09a4a0/LICENSE) | `DonutClient.key` adapts the context-aware key registration helper to make DonutSmp shortcuts gameplay-only. No test mod, mixin, or input injection was copied. |

License texts and notices are packaged in `META-INF/licenses/`. The upstream code is pinned for attribution, not fetched at build time. This change adds no runtime dependencies, credentials handling, remote downloads, telemetry, or network code. The existing user-triggered `/rtp` shortcut is unchanged. This review is scoped to the snippets above; it does not certify unrelated upstream mods or server-rule compliance.

CI runs `tests/check-jar.py` to check that the distribution has one client entrypoint, no nested executable dependencies or mixins, no test classes, and the required notices. `tests/check.sh` exercises combined filters, state changes, invalid filters, and existing preferences and surveys.
