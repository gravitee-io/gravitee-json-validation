/*
 * Copyright © 2015 The Gravitee team (http://gravitee.io)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.gravitee.json.validation;

import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import com.github.benmanes.caffeine.cache.Cache;
import com.networknt.schema.Schema;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class JsonSchemaValidatorImplTest {

    // --- Cache testing helpers ---
    @SuppressWarnings("unchecked")
    private static Cache<String, Schema> getCache() {
        try {
            java.lang.reflect.Field f = JsonSchemaValidatorImpl.class.getDeclaredField("SCHEMA_CACHE");
            f.setAccessible(true);
            return (Cache<String, Schema>) f.get(null);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static void clearCache() {
        getCache().invalidateAll();
    }

    private static long cacheSize() {
        return getCache().estimatedSize();
    }

    public static final String SIMPLE_SCHEMA = "src/test/resources/schema_simple.json";
    public static final String SCHEMA_WITH_DEFAULT_VALUE = "src/test/resources/schema_default_value.json";
    public static final String SCHEMA_WITH_NESTED_DEFAULT_VALUE = "src/test/resources/schema_nested_default_value.json";
    public static final String SCHEMA_WITH_NOT_ALLOWED_ADDITIONAL_PROPERTIES = "src/test/resources/schema_additional_properties.json";
    public static final String SCHEMA_WITH_NOT_ALLOWED_ADDITIONAL_PROPERTIES_AND_KEEP_PATTERN_PROPERTIES =
        "src/test/resources/schema_additional_properties_pattern_properties.json";
    public static final String SCHEMA_WITH_CUSTOM_REGEX = "src/test/resources/schema_custom_regex.json";
    public static final String SCHEMA_WITH_ALLOF_AND_DEFAULT_VALUE = "src/test/resources/schema_allof_default_value.json";
    public static final String SCHEMA_WITH_ONEOF_AND_DEFAULT_VALUE = "src/test/resources/schema_oneof_default_value.json";
    public static final String SCHEMA_WITH_ONEOF_NO_COMMON_DEFAULT = "src/test/resources/schema_oneof_no_common_default.json";
    public static final String SCHEMA_WITH_ONEOF_PARTIAL_REQUIRED = "src/test/resources/schema_oneof_partial_required.json";
    public static final String SCHEMA_WITH_ALLOF_WRAPPING_ONEOF = "src/test/resources/schema_allof_wrapping_oneof.json";
    public static final String SCHEMA_WITH_REF_TO_ONEOF = "src/test/resources/schema_real_case.json";
    public static final String SCHEMA_WITH_ONEOF_MULTIPLE_MATCH = "src/test/resources/schema_oneof_multiple_match.json";
    public static final String SCHEMA_WITH_ONEOF_REQUIRED_WITH_ROOT_DEFAULTS =
        "src/test/resources/schema_oneof_required_with_root_defaults.json";
    public static final String SCHEMA_WITH_ROOT_REF = "src/test/resources/schema_root_ref.json";
    public static final String SCHEMA_MULTIPLE_REQUIRED_NO_DEFAULTS = "src/test/resources/schema_multiple_required_no_defaults.json";
    public static final String SCHEMA_DEEPLY_NESTED_DEFAULTS = "src/test/resources/schema_deeply_nested_defaults.json";
    public static final String SCHEMA_NESTED_ADDITIONAL_PROPERTIES = "src/test/resources/schema_nested_additional_properties.json";
    public static final String SCHEMA_ONEOF_DISCRIMINATOR_WITH_REQUIRED =
        "src/test/resources/schema_oneof_discriminator_with_required.json";
    public static final String SCHEMA_ONEOF_NO_DISCRIMINATOR = "src/test/resources/schema_oneof_no_discriminator.json";
    public static final String SCHEMA_ONEOF_MIXED_CONST_FREEFORM = "src/test/resources/schema_oneof_mixed_const_freeform.json";
    public static final String SCHEMA_ONEOF_PATTERN_PROPERTIES = "src/test/resources/schema_oneof_pattern_properties.json";
    public static final String SCHEMA_DISCRIMINATED_ONEOF_INLINE = "src/test/resources/schema_discriminated_oneof_inline.json";
    public static final String SCHEMA_DISCRIMINATED_ONEOF_REF = "src/test/resources/schema_discriminated_oneof_ref.json";
    public static final String SCHEMA_DISCRIMINATED_IF_THEN = "src/test/resources/schema_discriminated_if_then.json";

    JsonSchemaValidator validator = new JsonSchemaValidatorImpl();

    @BeforeEach
    void setUp() {
        clearCache();
    }

    // -------------------------------------------------------------------------
    // Schema dialects
    // -------------------------------------------------------------------------

    @Nested
    class SchemaDialects {

        @ParameterizedTest
        @ValueSource(
            strings = {
                "https://json-schema.org/draft/2019-09/schema",
                "https://json-schema.org/draft/2019-09/schema#",
                "https://json-schema.org/draft/2020-12/schema",
                "https://json-schema.org/draft/2020-12/schema#",
            }
        )
        void should_validate_schema_that_declares_a_supported_dialect(String dialect) {
            String schema = """
                {
                  "$schema": "%s",
                  "id": "urn:test",
                  "type": "object",
                  "properties": {
                    "pattern": { "type": "string", "format": "regex" },
                    "extraction": {
                      "type": "object",
                      "properties": { "type": { "const": "GPT" } },
                      "required": ["type"]
                    }
                  },
                  "required": ["extraction"]
                }
                """.formatted(dialect);

            String result = validator.validate(schema, "{\"extraction\": {\"type\": \"GPT\"}, \"pattern\": \"(?i)abc\"}");
            assertThatJson(result).isEqualTo("{\"extraction\":{\"type\":\"GPT\"},\"pattern\":\"(?i)abc\"}");
        }

        @Test
        void should_reject_unknown_dialect_as_invalid_json() {
            String schema = """
                {
                  "$schema": "https://example.com/not-a-dialect",
                  "type": "object"
                }
                """;

            assertThatThrownBy(() -> validator.validate(schema, "{}"))
                .isInstanceOf(InvalidJsonException.class)
                .hasMessageContaining("Unknown dialect");
        }
    }

    // -------------------------------------------------------------------------
    // Basic validation
    // -------------------------------------------------------------------------

    @Nested
    class BasicValidation {

        @Test
        void should_return_json_content_when_valid() throws IOException {
            String schema = Files.readString(Path.of(SIMPLE_SCHEMA));
            String json = """
                { "name": "John",  "age": 30 }""";
            String result = validator.validate(schema, json);
            assertThatJson(result).isEqualTo(json);
        }

        @Test
        void should_throw_when_required_field_missing() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_DEFAULT_VALUE));

            assertThatThrownBy(() ->
                validator.validate(
                    schema,
                    """
                    { "age": 30, "citizenship": "FR" }"""
                )
            )
                .isInstanceOf(InvalidJsonException.class)
                .hasMessage("$: required property 'name' not found");
        }

        @Test
        void should_throw_when_field_has_wrong_type() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_DEFAULT_VALUE));

            assertThatThrownBy(() ->
                validator.validate(
                    schema,
                    """
                    { "name": "John", "age": true }"""
                )
            )
                .isInstanceOf(InvalidJsonException.class)
                .hasMessage("$.age: boolean found, integer expected");
        }

        @Test
        void should_throw_when_multiple_required_fields_missing_without_defaults() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_MULTIPLE_REQUIRED_NO_DEFAULTS));

            assertThatThrownBy(() -> validator.validate(schema, "{}"))
                .isInstanceOf(InvalidJsonException.class)
                .hasMessage(
                    """
                    $: required property 'firstName' not found
                    $: required property 'lastName' not found
                    $: required property 'email' not found"""
                );
        }
    }

    // -------------------------------------------------------------------------
    // Default value injection
    // -------------------------------------------------------------------------

    @Nested
    class DefaultInjection {

        @Test
        void should_inject_simple_default_value() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_DEFAULT_VALUE));

            String json = """
                { "name": "John",  "age": 30 }""";
            String result = validator.validate(schema, json);
            assertThatJson(result).isEqualTo(
                """
                {"citizenship":"USA","name":"John","age":30}"""
            );
        }

        @Test
        void should_inject_nested_defaults_from_empty_object() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_NESTED_DEFAULT_VALUE));

            String result = validator.validate(schema, "{\"additional-property\": true}");
            assertThatJson(result).isEqualTo(
                """
                {"additional-property":true,"address":{"city":"Lille"},"citizenship":"France","name":"John Doe"}"""
            );
        }

        @Test
        void should_inject_nested_defaults_when_parent_exists_but_child_missing() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_NESTED_DEFAULT_VALUE));

            String result = validator.validate(
                schema,
                """
                {"additional-property": true, "address": {}}"""
            );
            assertThatJson(result).isEqualTo(
                """
                {"additional-property":true,"address":{"city":"Paris"},"citizenship":"France","name":"John Doe"}"""
            );
        }

        @Test
        void should_inject_defaults_with_allOf() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_ALLOF_AND_DEFAULT_VALUE));

            String json = """
                {"citizenship": "FR"}""";
            String result = validator.validate(schema, json);
            assertThatJson(result).isEqualTo(
                """
                {"citizenship":"FR","status":"A"}"""
            );
        }

        @Test
        void should_inject_defaults_when_root_schema_is_a_ref() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_ROOT_REF));
            String result = validator.validate(schema, "{}");
            assertThatJson(result).isEqualTo(
                """
                {"timeout":5000}"""
            );
        }

        @Test
        void should_inject_defaults_in_deeply_nested_schema() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_DEEPLY_NESTED_DEFAULTS));

            String result = validator.validate(schema, "{}");
            assertThatJson(result).isEqualTo(
                """
                {"topField":"top-default","level1":{"level2":{"level3":{"value":"deep-default"}}}}
                """
            );
        }

        @Test
        void should_inject_defaults_at_deepest_level_when_parents_exist() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_DEEPLY_NESTED_DEFAULTS));

            String json = """
                {
                    "level1": {
                        "level2": {
                            "level3": {}
                        }
                    },
                    "topField": "provided"
                }
                """;
            String result = validator.validate(schema, json);
            assertThatJson(result).isEqualTo(
                """
                {
                  "topField":"provided",
                  "level1":{
                    "level2":{
                      "level3":{"value":"deep-default"}
                    }
                  }
                }
                """
            );
        }

        @Test
        void should_inject_optional_defaults_inside_array_elements() {
            String schema = """
                {
                  "$schema": "http://json-schema.org/draft-07/schema#",
                  "type": "object",
                  "properties": {
                    "endpoints": {
                      "type": "array",
                      "items": {
                        "type": "object",
                        "properties": {
                          "url": { "type": "string" },
                          "weight": { "type": "integer", "default": 1 },
                          "backup": { "type": "boolean", "default": false }
                        }
                      }
                    }
                  }
                }
                """;

            String result = validator.validate(
                schema,
                """
                {"endpoints": [{"url": "http://a"}, {"url": "http://b", "weight": 5}]}"""
            );
            assertThatJson(result).isEqualTo(
                """
                {"endpoints":[{"url":"http://a","weight":1,"backup":false},{"url":"http://b","weight":5,"backup":false}]}"""
            );
        }

        @Test
        void should_inject_defaults_when_schema_uses_root_ref() {
            String schema = """
                {
                  "$schema": "http://json-schema.org/draft-07/schema#",
                  "type": "object",
                  "properties": {
                    "name": { "type": "string" },
                    "enabled": { "type": "boolean", "default": true },
                    "child": { "$ref": "#" }
                  }
                }
                """;

            String result = validator.validate(
                schema,
                """
                {"name": "parent", "child": {"name": "nested"}}"""
            );
            assertThatJson(result).isEqualTo(
                """
                {"name":"parent","enabled":true,"child":{"name":"nested","enabled":true}}"""
            );
        }

        @Test
        void should_resolve_ref_with_escaped_json_pointer_tokens() {
            String schema = """
                {
                  "$schema": "http://json-schema.org/draft-07/schema#",
                  "type": "object",
                  "properties": {
                    "config": { "$ref": "#/$defs/my~1config~0type" }
                  },
                  "$defs": {
                    "my/config~type": {
                      "type": "object",
                      "properties": {
                        "timeout": { "type": "integer", "default": 30 }
                      }
                    }
                  }
                }
                """;

            String result = validator.validate(
                schema,
                """
                {"config": {}}"""
            );
            assertThatJson(result).isEqualTo(
                """
                {"config":{"timeout":30}}"""
            );
        }

        @Test
        void should_clear_nulls_and_inject_defaults() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_DEFAULT_VALUE));

            String json = """
                {
                    "name": "John",
                    "age": null,
                    "citizenship": null
                }
                """;
            String result = validator.validate(schema, json);

            assertThatJson(result).isEqualTo(
                """
                {"citizenship":"USA","name":"John"}
                """
            );
        }

        @Test
        void should_inject_optional_defaults_when_required_array_is_present() {
            String schema = """
                {
                  "$schema": "http://json-schema.org/draft-07/schema#",
                  "type": "object",
                  "properties": {
                    "requiredWithDefault": { "type": "string", "default": "req-default" },
                    "optionalWithDefault": { "type": "string", "default": "opt-default" },
                    "anotherOptional":     { "type": "boolean", "default": true }
                  },
                  "required": ["requiredWithDefault"]
                }
                """;

            String result = validator.validate(schema, "{}");

            assertThatJson(result).isEqualTo(
                """
                {"requiredWithDefault":"req-default","optionalWithDefault":"opt-default","anotherOptional":true}"""
            );
        }

        @Test
        void should_inject_optional_defaults_when_required_properties_are_supplied() {
            // Shape of the HTTP health-check schema: the gateway relies on the defaults of the optional properties.
            String schema = """
                {
                  "$schema": "http://json-schema.org/draft-07/schema#",
                  "type": "object",
                  "properties": {
                    "target": { "type": "string" },
                    "method": { "type": "string", "default": "GET" },
                    "overrideEndpointPath": { "type": "boolean", "default": true },
                    "failureThreshold": { "type": "integer", "default": 2 }
                  },
                  "required": ["target"],
                  "additionalProperties": false
                }
                """;

            String result = validator.validate(
                schema,
                """
                {"target":"/health","overrideEndpointPath":false}"""
            );

            assertThatJson(result).isEqualTo(
                """
                {"target":"/health","method":"GET","overrideEndpointPath":false,"failureThreshold":2}"""
            );
        }

        @Nested
        class OneOfBranchDefaults {

            private static final String SCHEMA = """
                {
                  "$schema": "http://json-schema.org/draft-07/schema#",
                  "type": "object",
                  "properties": {
                    "url": { "type": "string" }
                  },
                  "required": ["url"],
                  "oneOf": [
                    {
                      "properties": {
                        "mode": { "const": "INTROSPECTION" },
                        "introspectionEndpoint": { "type": "string", "default": "/introspect" }
                      },
                      "required": ["mode"]
                    },
                    {
                      "properties": {
                        "mode": { "const": "USERINFO" },
                        "userInfoEndpoint": { "type": "string", "default": "/userinfo" },
                        "claims": {
                          "type": "object",
                          "properties": {
                            "user": { "type": "string", "default": "sub" }
                          }
                        }
                      },
                      "required": ["mode"]
                    }
                  ]
                }
                """;

            @Test
            void should_inject_defaults_of_the_matching_branch_of_a_valid_configuration() {
                String result = validator.validate(
                    SCHEMA,
                    """
                    {"url":"http://as","mode":"USERINFO"}"""
                );

                assertThatJson(result).isEqualTo(
                    """
                    {"url":"http://as","mode":"USERINFO","userInfoEndpoint":"/userinfo"}"""
                );
            }

            @Test
            void should_inject_defaults_of_objects_declared_by_the_matching_branch() {
                String result = validator.validate(
                    SCHEMA,
                    """
                    {"url":"http://as","mode":"USERINFO","userInfoEndpoint":"/me","claims":{}}"""
                );

                assertThatJson(result).isEqualTo(
                    """
                    {"url":"http://as","mode":"USERINFO","userInfoEndpoint":"/me","claims":{"user":"sub"}}"""
                );
            }

            @Test
            void should_inject_defaults_of_a_branch_nested_in_a_property() {
                String schema = """
                    {
                      "$schema": "http://json-schema.org/draft-07/schema#",
                      "type": "object",
                      "properties": {
                        "proxy": { "$ref": "#/definitions/proxy" }
                      },
                      "definitions": {
                        "proxy": {
                          "type": "object",
                          "oneOf": [
                            { "properties": { "enabled": { "const": false } }, "additionalProperties": false },
                            {
                              "properties": {
                                "enabled": { "const": true },
                                "host": { "type": "string" },
                                "type": { "type": "string", "default": "HTTP" }
                              },
                              "required": ["host"],
                              "additionalProperties": false
                            }
                          ]
                        }
                      }
                    }
                    """;

                String result = validator.validate(
                    schema,
                    """
                    {"proxy":{"enabled":true,"host":"localhost"}}"""
                );

                assertThatJson(result).isEqualTo(
                    """
                    {"proxy":{"enabled":true,"host":"localhost","type":"HTTP"}}"""
                );
            }

            @Test
            void should_inject_branch_defaults_when_an_unrelated_oneOf_is_satisfied_by_several_branches() {
                String schema = """
                    {
                      "$schema": "http://json-schema.org/draft-07/schema#",
                      "type": "object",
                      "properties": {
                        "auth": {
                          "type": "object",
                          "oneOf": [
                            { "properties": { "x": { "type": "integer" } } },
                            { "properties": { "y": { "type": "integer" } } }
                          ]
                        },
                        "proxy": {
                          "type": "object",
                          "oneOf": [
                            { "properties": { "enabled": { "const": false } }, "additionalProperties": false },
                            {
                              "properties": {
                                "enabled": { "const": true },
                                "type": { "type": "string", "default": "HTTP" }
                              },
                              "additionalProperties": false
                            }
                          ]
                        }
                      }
                    }
                    """;

                String result = validator.validate(
                    schema,
                    """
                    {"auth":{"x":1,"y":2},"proxy":{"enabled":true}}"""
                );

                assertThatJson(result).isEqualTo(
                    """
                    {"auth":{"x":1,"y":2},"proxy":{"enabled":true,"type":"HTTP"}}"""
                );
            }

            @Test
            void should_not_inject_branch_defaults_when_several_branches_can_match() {
                String schema = """
                    {
                      "$schema": "http://json-schema.org/draft-07/schema#",
                      "type": "object",
                      "properties": { "name": { "type": "string" } },
                      "oneOf": [
                        { "properties": { "a": { "type": "string", "default": "a" } }, "not": { "required": ["b"] } },
                        { "properties": { "b": { "type": "string", "default": "b" } }, "required": ["b"] }
                      ]
                    }
                    """;

                String result = validator.validate(
                    schema,
                    """
                    {"name":"x","b":"set"}"""
                );

                assertThatJson(result).isEqualTo(
                    """
                    {"name":"x","b":"set"}"""
                );
            }

            @Test
            void should_discard_branch_defaults_that_would_invalidate_the_configuration() {
                String schema = """
                    {
                      "$schema": "http://json-schema.org/draft-07/schema#",
                      "type": "object",
                      "oneOf": [
                        {
                          "properties": {
                            "kind": { "const": "A" },
                            "size": { "type": "integer", "default": "not-an-integer" }
                          },
                          "required": ["kind"]
                        },
                        { "properties": { "kind": { "const": "B" } }, "required": ["kind"] }
                      ]
                    }
                    """;

                String result = validator.validate(
                    schema,
                    """
                    {"kind":"A"}"""
                );

                assertThatJson(result).isEqualTo(
                    """
                    {"kind":"A"}"""
                );
            }
        }

        @Test
        void should_inject_all_defaults_when_no_required_array() {
            String schema = """
                {
                  "$schema": "http://json-schema.org/draft-07/schema#",
                  "type": "object",
                  "properties": {
                    "first":  { "type": "string", "default": "first-default" },
                    "second": { "type": "boolean", "default": false },
                    "third":  { "type": "integer", "default": 42 }
                  }
                }
                """;

            String result = validator.validate(schema, "{}");

            assertThatJson(result).isEqualTo(
                """
                {"first":"first-default","second":false,"third":42}"""
            );
        }
    }

    // -------------------------------------------------------------------------
    // Additional properties removal
    // -------------------------------------------------------------------------

    @Nested
    class AdditionalProperties {

        @Test
        void should_remove_additional_properties() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_NOT_ALLOWED_ADDITIONAL_PROPERTIES));

            String json = """
                { "name": "John", "age": 30, "unknown": 30 }""";
            String result = validator.validate(schema, json);
            assertThatJson(result).isEqualTo(
                """
                {"name":"John","age":30}"""
            );
        }

        @Test
        void should_remove_additional_properties_keeping_pattern_properties() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_NOT_ALLOWED_ADDITIONAL_PROPERTIES_AND_KEEP_PATTERN_PROPERTIES));

            String json = """
                { "name": "John", "to-keep": "value", "age": 30, "unknown": 30 }""";
            String result = validator.validate(schema, json);
            assertThatJson(result).isEqualTo(
                """
                {"name":"John","to-keep":"value","age":30}"""
            );
        }

        @Test
        void should_remove_additional_properties_in_nested_object() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_NESTED_ADDITIONAL_PROPERTIES));

            String json = """
                {
                    "name": "test",
                    "config": {
                        "timeout": 5000,
                        "retries": 3,
                        "unknownField": "should-be-removed"
                    }
                }
                """;
            String result = validator.validate(schema, json);
            assertThatJson(result).isEqualTo(
                """
                {"name":"test","config":{"retries":3,"timeout":5000}}
                """
            );
        }
    }

    // -------------------------------------------------------------------------
    // Custom regex validation
    // -------------------------------------------------------------------------

    @Nested
    class CustomRegex {

        @ParameterizedTest
        @ValueSource(strings = { "regex", "java-regex" })
        void should_accept_valid_regex(String regexFormat) throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_CUSTOM_REGEX)).replace("regex", regexFormat);
            String json = "{ \"name\": \"^.*[A-Za-z]\\\\d*$\", \"valid\": true }";
            String result = validator.validate(schema, json);
            assertThatJson(result).isEqualTo("{\"valid\":true,\"name\":\"^.*[A-Za-z]\\\\d*$\"}");
        }

        @ParameterizedTest
        @ValueSource(strings = { "regex", "java-regex" })
        void should_reject_invalid_regex(String regexFormat) throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_CUSTOM_REGEX)).replace("regex", regexFormat);

            assertThatThrownBy(() ->
                validator.validate(
                    schema,
                    """
                    { "name": "( INVALID regex", "valid": true }"""
                )
            )
                .isInstanceOf(InvalidJsonException.class)
                .hasMessage("$.name: does not match the %s pattern".formatted(regexFormat));
        }
    }

    // -------------------------------------------------------------------------
    // uniqueItemProperties keyword
    // -------------------------------------------------------------------------

    @Nested
    class UniqueItemProperties {

        private static final String SCHEMA = """
            {
              "type": "object",
              "properties": {
                "items": {
                  "type": "array",
                  "uniqueItemProperties": ["name", "code"],
                  "items": {
                    "type": "object",
                    "properties": { "name": { "type": "string" }, "code": { "type": "integer" } }
                  }
                }
              }
            }""";

        @Test
        void should_accept_items_with_distinct_values() {
            String json = """
                { "items": [{ "name": "a", "code": 1 }, { "name": "b", "code": 2 }] }""";
            assertThatJson(validator.validate(SCHEMA, json)).isEqualTo(json);
        }

        @Test
        void should_reject_items_repeating_a_value() {
            assertThatThrownBy(() ->
                validator.validate(
                    SCHEMA,
                    """
                    { "items": [{ "name": "a", "code": 1 }, { "name": "a", "code": 2 }, { "name": "a", "code": 3 }] }"""
                )
            )
                .isInstanceOf(InvalidJsonException.class)
                .hasMessage("$.items: must have a different name on each item, but \"a\" is repeated");
        }

        @Test
        void should_check_each_property_on_its_own() {
            assertThatThrownBy(() ->
                validator.validate(
                    SCHEMA,
                    """
                    { "items": [{ "name": "a", "code": 1 }, { "name": "b", "code": 1 }] }"""
                )
            )
                .isInstanceOf(InvalidJsonException.class)
                .hasMessage("$.items: must have a different code on each item, but 1 is repeated");
        }

        @Test
        void should_ignore_items_without_the_property() {
            String json = """
                { "items": [{ "name": "a" }, { "code": 1 }, { "code": 2 }, {}, {}] }""";
            assertThatJson(validator.validate(SCHEMA, json)).isEqualTo(json);
        }

        @Test
        void should_apply_inside_a_discriminated_oneOf_branch() {
            String schema = """
                {
                  "$schema": "https://json-schema.org/draft/2020-12/schema",
                  "type": "object",
                  "properties": {
                    "questions": {
                      "type": "array",
                      "uniqueItemProperties": ["name"],
                      "items": {
                        "type": "object",
                        "oneOf": [
                          {
                            "properties": {
                              "type": { "const": "CHOICE" },
                              "name": { "type": "string" },
                              "choices": {
                                "type": "array",
                                "uniqueItemProperties": ["name"],
                                "items": { "type": "object", "properties": { "name": { "type": "string" } } }
                              }
                            },
                            "required": ["type", "name", "choices"]
                          },
                          {
                            "properties": { "type": { "const": "NOUL" }, "name": { "type": "string" } },
                            "required": ["type", "name"]
                          }
                        ]
                      }
                    }
                  }
                }""";

            assertThatThrownBy(() ->
                validator.validate(
                    schema,
                    """
                    { "questions": [
                      { "type": "NOUL", "name": "q" },
                      { "type": "CHOICE", "name": "c", "choices": [{ "name": "x" }, { "name": "x" }] }
                    ] }"""
                )
            )
                .isInstanceOf(InvalidJsonException.class)
                .hasMessage("$.questions[1].choices: must have a different name on each item, but \"x\" is repeated");
            assertThatThrownBy(() ->
                validator.validate(
                    schema,
                    """
                    { "questions": [{ "type": "NOUL", "name": "q" }, { "type": "NOUL", "name": "q" }] }"""
                )
            )
                .isInstanceOf(InvalidJsonException.class)
                .hasMessage("$.questions: must have a different name on each item, but \"q\" is repeated");
        }

        @Test
        void should_reject_a_schema_whose_keyword_is_not_an_array_of_names() {
            assertThatThrownBy(() ->
                validator.validate(
                    """
                    { "type": "array", "uniqueItemProperties": "name" }""",
                    "[]"
                )
            )
                .isInstanceOf(InvalidJsonException.class)
                .hasMessageContaining("uniqueItemProperties must be an array of property names");
        }

        @ParameterizedTest
        @ValueSource(
            strings = {
                "[{ \"code\": 1 }, { \"code\": 1.0 }]", "[{ \"code\": 1.0 }, { \"code\": 1.00 }]", "[{ \"code\": 10 }, { \"code\": 1e1 }]",
            }
        )
        void should_compare_numbers_by_value(String json) {
            assertThatThrownBy(() ->
                validator.validate(
                    """
                    { "type": "array", "uniqueItemProperties": ["code"] }""",
                    json
                )
            )
                .isInstanceOf(InvalidJsonException.class)
                .hasMessageStartingWith("$: must have a different code on each item, but ");
        }

        /**
         * Default injection copies the default of a property into every item missing it: a default on a property that
         * must be unique could only manufacture duplicates, so the schema itself is refused.
         */
        @ParameterizedTest
        @ValueSource(
            strings = {
                // optional property
                """
                { "type": "array", "uniqueItemProperties": ["name"],
                  "items": { "type": "object", "properties": { "name": { "type": "string", "default": "x" } } } }""",
                // required property
                """
                { "type": "array", "uniqueItemProperties": ["name"],
                  "items": { "type": "object", "properties": { "name": { "type": "string", "default": "x" } }, "required": ["name"] } }""",
                // property of a oneOf branch
                """
                { "type": "array", "uniqueItemProperties": ["name"],
                  "items": { "type": "object", "oneOf": [
                    { "properties": { "type": { "const": "A" }, "name": { "type": "string", "default": "x" } }, "required": ["type"] },
                    { "properties": { "type": { "const": "B" } }, "required": ["type"] }
                  ] } }""",
                // property of the then of a conditional
                """
                { "type": "array", "uniqueItemProperties": ["name"],
                  "items": { "type": "object", "properties": { "type": { "type": "string" } }, "allOf": [
                    { "if": { "properties": { "type": { "const": "A" } }, "required": ["type"] },
                      "then": { "properties": { "name": { "type": "string", "default": "x" } }, "required": ["name"] } }
                  ] } }""",
                // property of the else of a conditional
                """
                { "type": "array", "uniqueItemProperties": ["name"],
                  "items": { "type": "object", "if": { "properties": { "type": { "const": "A" } }, "required": ["type"] },
                    "then": { "properties": { "type": { "const": "A" } } },
                    "else": { "properties": { "name": { "type": "string", "default": "x" } } } } }""",
                // items and property behind $refs
                """
                { "type": "object", "properties": { "list": { "type": "array", "uniqueItemProperties": ["name"], "items": { "$ref": "#/definitions/item" } } },
                  "definitions": { "item": { "type": "object", "properties": { "name": { "$ref": "#/definitions/name" } } }, "name": { "type": "string", "default": "x" } } }""",
            }
        )
        void should_refuse_a_schema_giving_a_default_to_a_unique_property(String schema) {
            assertThatThrownBy(() -> validator.validate(schema, "[{}, {}]"))
                .isInstanceOf(InvalidJsonException.class)
                .hasMessageContaining("the property name is listed in uniqueItemProperties, it cannot have a default");
        }

        @Test
        void should_return_a_document_that_validates_again() {
            String schema = """
                { "type": "object", "properties": { "list": { "type": "array", "uniqueItemProperties": ["name"],
                  "items": { "type": "object", "properties": { "name": { "type": "string" }, "enabled": { "type": "boolean", "default": true } } } } } }""";

            String validated = validator.validate(schema, "{ \"list\": [{ \"name\": \"a\" }, { \"name\": \"b\" }, {}] }");

            assertThatJson(validated).isEqualTo(
                "{ \"list\": [{ \"name\": \"a\", \"enabled\": true }, { \"name\": \"b\", \"enabled\": true }, { \"enabled\": true }] }"
            );
            assertThatJson(validator.validate(schema, validated)).isEqualTo(validated);
        }
    }

    // -------------------------------------------------------------------------
    // OneOf handling
    // -------------------------------------------------------------------------

    @Nested
    class OneOf {

        @Test
        void should_inject_defaults_with_oneOf() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_ONEOF_AND_DEFAULT_VALUE));

            String json = """
                {
                    "http": {
                        "keepAlive": true
                    }
                }
                """;
            String result = validator.validate(schema, json);
            assertThatJson(result).isEqualTo(
                """
                {"http":{"protocol":"HTTP1","keepAlive":true}}"""
            );
        }

        @Test
        void should_throw_when_oneOf_has_no_common_required_defaults() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_ONEOF_NO_COMMON_DEFAULT));

            assertThatThrownBy(() -> validator.validate(schema, "{}"))
                .isInstanceOf(InvalidJsonException.class)
                .hasMessage("$: must be valid to one and only one schema, but 0 are valid");
        }

        @Test
        void should_only_inject_common_required_defaults() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_ONEOF_PARTIAL_REQUIRED));

            String json = """
                { "onlyInFirst": "provided" }
                """;
            String result = validator.validate(schema, json);

            assertThatJson(result).isEqualTo(
                """
                {"common":"defaultCommon","onlyInFirst":"provided"}"""
            );
        }

        @Test
        void should_inject_defaults_when_allOf_wraps_oneOf() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_ALLOF_WRAPPING_ONEOF));

            String json = """
                { "http": { "version": "HTTP_1_1" } }
                """;
            String result = validator.validate(schema, json);

            assertThatJson(result).isEqualTo(
                """
                {"http":{"readTimeout":5000,"version":"HTTP_1_1"}}"""
            );
        }

        @Test
        void should_inject_defaults_when_ref_to_oneOf() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_REF_TO_ONEOF));

            String json = """
                { "http": { "connectTimeout": 5000 } }
                """;
            String result = validator.validate(schema, json);

            assertThatJson(result).isEqualTo(
                """
                {"http":{"connectTimeout":5000,"readTimeout":10000,"version":"HTTP_1_1"}}"""
            );
        }

        @Test
        void should_inject_defaults_when_ref_to_oneOf_with_second_subschema_discriminator() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_REF_TO_ONEOF));

            String json = """
                {
                    "http": {
                        "version": "HTTP_2"
                    }
                }
                """;
            String result = validator.validate(schema, json);

            assertThatJson(result).isEqualTo(
                """
                {"http":{"readTimeout":10000,"connectTimeout":3000,"version":"HTTP_2"}}
                """
            );
        }

        @Test
        void should_default_to_first_subschema_when_multiple_oneOf_match() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_ONEOF_MULTIPLE_MATCH));

            String json = """
                { "config": { "timeout": 5000 } }
                """;
            String result = validator.validate(schema, json);

            assertThatJson(result).isEqualTo(
                """
                {"config":{"timeout":5000,"type":"TYPE_A"}}"""
            );
        }

        @Test
        void should_inject_root_default_when_discriminator_matches_subschema() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_ONEOF_REQUIRED_WITH_ROOT_DEFAULTS));
            String json = """
                { "partyType": "NATURAL" }""";
            String result = validator.validate(schema, json);
            assertThatJson(result).isEqualTo(
                """
                {"name":"ACME","partyType":"NATURAL"}"""
            );
        }

        @Test
        void should_inject_root_defaults_when_input_empty() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_WITH_ONEOF_REQUIRED_WITH_ROOT_DEFAULTS));
            String json = "{\n}";
            String result = validator.validate(schema, json);
            assertThatJson(result).isEqualTo(
                """
                {"name":"ACME","partyType":"COMPANY"}"""
            );
        }

        @Test
        void should_preserve_pattern_properties_in_oneOf_subschema() throws IOException {
            String schema = Files.readString(Path.of(SCHEMA_ONEOF_PATTERN_PROPERTIES));

            String json = """
                {
                    "endpoint": {
                        "x-custom-header": "value"
                    }
                }
                """;
            String result = validator.validate(schema, json);

            assertThatJson(result).isEqualTo(
                """
                {"endpoint": {"type":"HTTP","timeout":5000,"x-custom-header":"value"}}"""
            );
        }

        @Nested
        class DiscriminatorWithRequiredFields {

            @Test
            void should_choose_first_subschema_and_inject_required_defaults_when_no_discriminator() throws IOException {
                String schema = Files.readString(Path.of(SCHEMA_ONEOF_DISCRIMINATOR_WITH_REQUIRED));

                String json = """
                    {
                        "endpoint": {}
                    }
                    """;
                String result = validator.validate(schema, json);

                assertThatJson(result).isEqualTo(
                    """
                    {"endpoint": {"keepAliveTimeout":30000,"readTimeout":10000,"connectTimeout":5000,"type":"HTTP"}}"""
                );
            }

            @Test
            void should_inject_required_defaults_when_first_subschema_discriminator_provided() throws IOException {
                String schema = Files.readString(Path.of(SCHEMA_ONEOF_DISCRIMINATOR_WITH_REQUIRED));

                String json = """
                    {
                        "endpoint": {
                            "type": "HTTP"
                        }
                    }
                    """;
                String result = validator.validate(schema, json);

                assertThatJson(result).isEqualTo(
                    """
                    {"endpoint": {"keepAliveTimeout":30000,"readTimeout":10000,"connectTimeout":5000,"type":"HTTP"}}"""
                );
            }

            @Test
            void should_inject_required_defaults_when_second_subschema_discriminator_provided() throws IOException {
                String schema = Files.readString(Path.of(SCHEMA_ONEOF_DISCRIMINATOR_WITH_REQUIRED));

                String json = """
                    {
                        "endpoint": {
                            "type": "GRPC"
                        }
                    }
                    """;
                String result = validator.validate(schema, json);

                assertThatJson(result).isEqualTo(
                    """
                    {"endpoint": {"port":443,"readTimeout":5000,"connectTimeout":3000,"type":"GRPC"}}"""
                );
            }
        }

        @Nested
        class SubschemaFallback {

            @Test
            void should_pick_first_subschema_when_oneOf_has_no_discriminator() throws IOException {
                String schema = Files.readString(Path.of(SCHEMA_ONEOF_NO_DISCRIMINATOR));

                String json = """
                    {
                        "endpoint": {}
                    }
                    """;
                String result = validator.validate(schema, json);

                assertThatJson(result).isEqualTo(
                    """
                    {"endpoint": {"host":"localhost","port":8080}}"""
                );
            }

            @Test
            void should_throw_when_discriminator_matches_no_branch() throws IOException {
                String schema = Files.readString(Path.of(SCHEMA_ONEOF_DISCRIMINATOR_WITH_REQUIRED));

                String json = """
                    {
                        "endpoint": {
                            "type": "UNKNOWN"
                        }
                    }
                    """;

                assertThatThrownBy(() -> validator.validate(schema, json))
                    .isInstanceOf(InvalidJsonException.class)
                    .hasMessageContaining("must be valid to one and only one schema");
            }

            @Test
            void should_match_freeform_branch_when_const_branch_does_not_match() throws IOException {
                String schema = Files.readString(Path.of(SCHEMA_ONEOF_MIXED_CONST_FREEFORM));

                String json = """
                    {
                        "endpoint": {
                            "mode": "CUSTOM"
                        }
                    }
                    """;
                String result = validator.validate(schema, json);

                assertThatJson(result).isEqualTo(
                    """
                    {"endpoint": {"mode":"CUSTOM","label":"free"}}"""
                );
            }

            @Test
            void should_report_errors_of_branch_declaring_the_fields_rather_than_inject_into_a_tolerant_branch() {
                // Shape of the OAS validation policy: the first branch tolerates any extra field, so injecting its
                // default would make the configuration formally valid while ignoring the invalid sourceUrl.
                String schema = """
                    {
                      "type": "object",
                      "oneOf": [
                        { "properties": { "resourceName": { "type": "string", "default": "" } }, "required": ["resourceName"] },
                        { "properties": { "sourceUrl": { "type": "string" } }, "required": ["sourceUrl"] }
                      ]
                    }
                    """;

                assertThatThrownBy(() -> validator.validate(schema, "{\"sourceUrl\": 12}"))
                    .isInstanceOf(InvalidJsonException.class)
                    .hasMessage("$.sourceUrl: integer found, string expected");
            }

            @Test
            void should_not_infer_a_discriminator_required_by_the_schema_holding_the_oneOf() {
                // Shape of the Kafka message encryption and JSON to TOON policies: "mode" has no default, so a
                // configuration omitting it must be rejected rather than silently get the first variant.
                String schema = """
                    {
                      "type": "object",
                      "required": ["mode"],
                      "oneOf": [
                        { "properties": { "mode": { "const": "A" }, "a": { "type": "string" } }, "additionalProperties": false },
                        { "properties": { "mode": { "const": "B" }, "b": { "type": "string" } }, "additionalProperties": false }
                      ]
                    }
                    """;

                assertThatThrownBy(() -> validator.validate(schema, "{\"a\": \"x\"}"))
                    .isInstanceOf(InvalidJsonException.class)
                    .hasMessage("$: required property 'mode' not found");
            }

            @Test
            void should_keep_first_branch_when_discriminator_is_absent_instead_of_guessing_from_fields() {
                // Shape of the webhook signature policies: guessing from "delimiter" would turn "enabled" on.
                String schema = """
                    {
                      "type": "object",
                      "properties": {
                        "scheme": {
                          "type": "object",
                          "oneOf": [
                            { "properties": { "enabled": { "const": false } } },
                            { "properties": { "enabled": { "const": true }, "delimiter": { "type": "string" } }, "required": ["delimiter"] }
                          ]
                        }
                      }
                    }
                    """;

                assertThatJson(validator.validate(schema, "{\"scheme\": {\"delimiter\": \".\"}}")).isEqualTo(
                    """
                    {"scheme": {"enabled": false, "delimiter": "."}}"""
                );
            }

            @Test
            void should_only_inject_discriminators_constrained_by_the_selected_branch() {
                // Shape of the LLM proxy model governance: "aliasOnly" is a discriminator of the second branch only,
                // the first branch merely gives it a default and must not get it injected.
                String schema = """
                    {
                      "type": "object",
                      "properties": {
                        "governance": {
                          "type": "object",
                          "oneOf": [
                            { "properties": { "aliasOnly": { "type": "boolean", "default": false }, "modelPattern": { "const": "" } } },
                            { "properties": { "aliasOnly": { "const": false }, "modelPattern": { "type": "string", "default": "", "pattern": "^.+$" } } }
                          ]
                        }
                      }
                    }
                    """;

                assertThatJson(validator.validate(schema, "{\"governance\": {}}")).isEqualTo(
                    """
                    {"governance": {"modelPattern": ""}}"""
                );
            }

            @Test
            void should_keep_every_block_when_branches_combine_optional_sections() {
                // Shape of the RabbitMQ / MQTT5 / JMS shared configurations: the first branch (producer only) used to
                // be selected, silently dropping the consumer block as soon as any correction was needed.
                String schema = """
                    {
                      "type": "object",
                      "oneOf": [
                        { "properties": { "producer": { "type": "object" } }, "required": ["producer"], "additionalProperties": false },
                        { "properties": { "consumer": { "type": "object" } }, "required": ["consumer"], "additionalProperties": false },
                        {
                          "properties": { "producer": { "type": "object" }, "consumer": { "type": "object" } },
                          "required": ["producer", "consumer"],
                          "additionalProperties": false
                        }
                      ]
                    }
                    """;

                assertThatJson(
                    validator.validate(schema, "{\"producer\": {\"topic\": \"p\"}, \"consumer\": {\"topic\": \"c\"}, \"unknown\": 1}")
                ).isEqualTo(
                    """
                    {"producer": {"topic": "p"}, "consumer": {"topic": "c"}}"""
                );
            }
        }
    }

    // -------------------------------------------------------------------------
    // Discriminated unions: the same "authentication" variants (CLIENT_SECRET / CLIENT_CERTIFICATE)
    // expressed as an inline oneOf, a oneOf of $refs, and a type enum + allOf/if/then. All three forms
    // must produce exactly the same outcome.
    // -------------------------------------------------------------------------

    @Nested
    class DiscriminatedUnion {

        private static final String URL = "https://x.services.ai.azure.com/api/projects/p";

        private String validate(String schemaPath, String authentication) throws IOException {
            String schema = Files.readString(Path.of(schemaPath));
            return validator.validate(schema, configuration(authentication));
        }

        private String configuration(String authentication) {
            return """
            { "url": "%s", "authentication": %s }""".formatted(URL, authentication);
        }

        @ParameterizedTest
        @ValueSource(strings = { SCHEMA_DISCRIMINATED_ONEOF_INLINE, SCHEMA_DISCRIMINATED_ONEOF_REF, SCHEMA_DISCRIMINATED_IF_THEN })
        void should_reject_default_variant_when_its_required_field_is_missing(String schemaPath) {
            assertThatThrownBy(() ->
                validate(
                    schemaPath,
                    """
                    { "tenantId": "t", "clientId": "c" }"""
                )
            )
                .isInstanceOf(InvalidJsonException.class)
                .hasMessage("$.authentication: required property 'clientSecret' not found");
        }

        @ParameterizedTest
        @ValueSource(strings = { SCHEMA_DISCRIMINATED_ONEOF_INLINE, SCHEMA_DISCRIMINATED_ONEOF_REF, SCHEMA_DISCRIMINATED_IF_THEN })
        void should_reject_instead_of_defaulting_discriminator_when_fields_belong_to_another_variant(String schemaPath) {
            assertThatThrownBy(() ->
                validate(
                    schemaPath,
                    """
                    { "tenantId": "t", "clientId": "c", "certificate": "-----BEGIN..." }"""
                )
            )
                .isInstanceOf(InvalidJsonException.class)
                .hasMessageContaining("$.authentication: required property 'type' not found")
                .hasMessageNotContaining("must be valid to one and only one schema")
                .hasMessageNotContaining("certificate");
        }

        @ParameterizedTest
        @ValueSource(strings = { SCHEMA_DISCRIMINATED_ONEOF_INLINE, SCHEMA_DISCRIMINATED_ONEOF_REF, SCHEMA_DISCRIMINATED_IF_THEN })
        void should_reject_wrong_type_in_matching_variant(String schemaPath) {
            assertThatThrownBy(() ->
                validate(
                    schemaPath,
                    """
                    { "type": "CLIENT_SECRET", "tenantId": "t", "clientId": "c", "clientSecret": 12 }"""
                )
            )
                .isInstanceOf(InvalidJsonException.class)
                .hasMessage("$.authentication.clientSecret: integer found, string expected");
        }

        @ParameterizedTest
        @ValueSource(strings = { SCHEMA_DISCRIMINATED_ONEOF_INLINE, SCHEMA_DISCRIMINATED_ONEOF_REF, SCHEMA_DISCRIMINATED_IF_THEN })
        void should_remove_unknown_property_from_matching_variant(String schemaPath) throws IOException {
            String result = validate(
                schemaPath,
                """
                { "type": "CLIENT_SECRET", "tenantId": "t", "clientId": "c", "clientSecret": "s", "foo": 1 }"""
            );

            assertThatJson(result).isEqualTo(
                configuration(
                    """
                    { "type": "CLIENT_SECRET", "tenantId": "t", "clientId": "c", "clientSecret": "s" }"""
                )
            );
        }

        @ParameterizedTest
        @ValueSource(strings = { SCHEMA_DISCRIMINATED_ONEOF_INLINE, SCHEMA_DISCRIMINATED_ONEOF_REF, SCHEMA_DISCRIMINATED_IF_THEN })
        void should_remove_property_of_previous_variant_when_type_changes(String schemaPath) throws IOException {
            String result = validate(
                schemaPath,
                """
                { "type": "CLIENT_CERTIFICATE", "tenantId": "t", "clientId": "c", "certificate": "-----BEGIN...", "clientSecret": "old" }"""
            );

            assertThatJson(result).isEqualTo(
                configuration(
                    """
                    { "type": "CLIENT_CERTIFICATE", "tenantId": "t", "clientId": "c", "certificate": "-----BEGIN..." }"""
                )
            );
        }

        @ParameterizedTest
        @ValueSource(strings = { SCHEMA_DISCRIMINATED_ONEOF_INLINE, SCHEMA_DISCRIMINATED_ONEOF_REF, SCHEMA_DISCRIMINATED_IF_THEN })
        void should_keep_valid_client_secret_configuration_unchanged(String schemaPath) throws IOException {
            String authentication = """
                { "type": "CLIENT_SECRET", "tenantId": "t", "clientId": "c", "clientSecret": "s" }""";

            assertThatJson(validate(schemaPath, authentication)).isEqualTo(configuration(authentication));
        }

        @ParameterizedTest
        @ValueSource(strings = { SCHEMA_DISCRIMINATED_ONEOF_INLINE, SCHEMA_DISCRIMINATED_ONEOF_REF, SCHEMA_DISCRIMINATED_IF_THEN })
        void should_keep_valid_client_certificate_configuration_unchanged(String schemaPath) throws IOException {
            String authentication = """
                { "type": "CLIENT_CERTIFICATE", "tenantId": "t", "clientId": "c", "certificate": "-----BEGIN...", "privateKeyPassword": "p" }""";

            assertThatJson(validate(schemaPath, authentication)).isEqualTo(configuration(authentication));
        }

        @ParameterizedTest
        @ValueSource(strings = { SCHEMA_DISCRIMINATED_ONEOF_INLINE, SCHEMA_DISCRIMINATED_ONEOF_REF, SCHEMA_DISCRIMINATED_IF_THEN })
        void should_inject_default_discriminator_when_fields_fit_default_variant(String schemaPath) throws IOException {
            String result = validate(
                schemaPath,
                """
                { "tenantId": "t", "clientId": "c", "clientSecret": "s" }"""
            );

            assertThatJson(result).isEqualTo(
                configuration(
                    """
                    { "type": "CLIENT_SECRET", "tenantId": "t", "clientId": "c", "clientSecret": "s" }"""
                )
            );
        }

        @ParameterizedTest
        @ValueSource(strings = { SCHEMA_DISCRIMINATED_ONEOF_INLINE, SCHEMA_DISCRIMINATED_ONEOF_REF, SCHEMA_DISCRIMINATED_IF_THEN })
        void should_reject_missing_required_field_of_explicit_variant(String schemaPath) {
            assertThatThrownBy(() ->
                validate(
                    schemaPath,
                    """
                    { "type": "CLIENT_CERTIFICATE", "tenantId": "t", "clientId": "c" }"""
                )
            )
                .isInstanceOf(InvalidJsonException.class)
                .hasMessage("$.authentication: required property 'certificate' not found");
        }

        @Test
        void should_not_prune_properties_of_a_single_conditional_toggle() {
            String schema = """
                {
                  "type": "object",
                  "properties": {
                    "enabled": { "type": "boolean", "default": false },
                    "host": { "type": "string" }
                  },
                  "allOf": [
                    { "if": { "properties": { "enabled": { "const": true } } }, "then": { "required": ["host"] } }
                  ],
                  "additionalProperties": false
                }
                """;
            String json = """
                { "enabled": false, "host": "proxy" }""";

            assertThatJson(validator.validate(schema, json)).isEqualTo(json);
        }
    }

    // -------------------------------------------------------------------------
    // Cache behavior
    // -------------------------------------------------------------------------

    @Nested
    class CacheBehavior {

        @Test
        void should_cache_schema_once_for_repeated_validation() throws IOException {
            String schema = Files.readString(Path.of(SIMPLE_SCHEMA));
            String json = """
                { "name": "John", "age": 30 }""";

            assertThat(cacheSize()).isZero();

            validator.validate(schema, json);
            assertThat(cacheSize()).isOne();

            validator.validate(schema, json);
            assertThat(cacheSize()).isOne();
        }

        @Test
        void should_cache_two_entries_for_two_different_schemas() throws IOException {
            String schema1 = Files.readString(Path.of(SIMPLE_SCHEMA));
            String schema2 = Files.readString(Path.of(SCHEMA_WITH_DEFAULT_VALUE));
            String json = """
                { "name": "John", "age": 30 }""";

            validator.validate(schema1, json);
            assertThat(cacheSize()).isOne();

            validator.validate(schema2, json);
            assertThat(cacheSize()).isEqualTo(2);
        }

        @Test
        void should_not_cache_when_schema_is_empty_or_null() {
            validator.validate("", "{ } ");
            assertThat(cacheSize()).isZero();

            validator.validate(null, "{ } ");
            assertThat(cacheSize()).isZero();
        }

        @Test
        void should_cache_once_under_concurrency() throws Exception {
            String schema = Files.readString(Path.of(SIMPLE_SCHEMA));
            String json = """
                { "name": "John", "age": 30 }""";

            int threads = 8;
            CountDownLatch start = new CountDownLatch(1);
            CountDownLatch done = new CountDownLatch(threads);
            java.util.concurrent.atomic.AtomicReference<Throwable> errorReference = new java.util.concurrent.atomic.AtomicReference<>();

            try (ExecutorService es = Executors.newFixedThreadPool(threads)) {
                for (int i = 0; i < threads; i++) {
                    es.submit(() -> {
                        try {
                            if (!start.await(5, java.util.concurrent.TimeUnit.SECONDS)) {
                                throw new IllegalStateException("Timed out waiting for start latch");
                            }
                            validator.validate(schema, json);
                        } catch (Throwable e) {
                            errorReference.set(e);
                        } finally {
                            done.countDown();
                        }
                    });
                }

                start.countDown();
                boolean finished = done.await(10, java.util.concurrent.TimeUnit.SECONDS);

                assertThat(finished).as("Test threads timed out").isTrue();
                assertThat(errorReference.get()).as("Validation failed in a concurrent thread").isNull();
                assertThat(cacheSize()).isOne();
            }
        }
    }

    // -------------------------------------------------------------------------
    // Regression tests
    // -------------------------------------------------------------------------

    @Nested
    class Regressions {

        @Test
        void should_not_stack_overflow_on_circular_ref() {
            String schema = """
                {
                  "$schema": "http://json-schema.org/draft-07/schema#",
                  "type": "object",
                  "required": ["foo"],
                  "properties": {
                    "foo": { "$ref": "#/$defs/A" }
                  },
                  "$defs": {
                    "A": { "$ref": "#/$defs/B" },
                    "B": { "$ref": "#/$defs/A" }
                  }
                }
                """;

            assertThatThrownBy(() -> validator.validate(schema, "{}"))
                .isInstanceOf(InvalidJsonException.class)
                .hasMessageContaining("required property 'foo' not found");
        }

        @Test
        void should_inject_default_in_array_element_when_required_field_missing() {
            String schema = """
                {
                  "$schema": "http://json-schema.org/draft-07/schema#",
                  "type": "object",
                  "properties": {
                    "items": {
                      "type": "array",
                      "items": {
                        "type": "object",
                        "required": ["status"],
                        "properties": {
                          "status": { "type": "string", "default": "active" }
                        }
                      }
                    }
                  }
                }
                """;

            String result = validator.validate(schema, "{\"items\": [{}]}");
            assertThatJson(result).isEqualTo(
                """
                {"items":[{"status":"active"}]}"""
            );
        }

        @Test
        void should_inject_default_in_nested_array_element() {
            String schema = """
                {
                  "$schema": "http://json-schema.org/draft-07/schema#",
                  "type": "object",
                  "properties": {
                    "config": {
                      "type": "object",
                      "properties": {
                        "rules": {
                          "type": "array",
                          "items": {
                            "type": "object",
                            "required": ["priority"],
                            "properties": {
                              "priority": { "type": "integer", "default": 0 },
                              "name": { "type": "string" }
                            }
                          }
                        }
                      }
                    }
                  }
                }
                """;

            String result = validator.validate(
                schema,
                """
                {"config": {"rules": [{"name": "rule1"}, {"name": "rule2"}]}}"""
            );
            assertThatJson(result).isEqualTo(
                """
                {"config":{"rules":[{"priority":0,"name":"rule1"},{"priority":0,"name":"rule2"}]}}"""
            );
        }

        @Test
        void should_resolve_required_default_when_property_name_contains_slash() {
            String schema = """
                {
                  "$schema": "http://json-schema.org/draft-07/schema#",
                  "type": "object",
                  "properties": {
                    "a/b": {
                      "type": "object",
                      "required": ["status"],
                      "properties": {
                        "status": { "type": "string", "default": "active" }
                      }
                    }
                  }
                }
                """;

            String result = validator.validate(
                schema,
                """
                {"a/b": {}}"""
            );
            assertThatJson(result).isEqualTo(
                """
                {"a/b":{"status":"active"}}"""
            );
        }

        @Test
        void should_not_swallow_sibling_error_whose_path_shares_a_oneOf_prefix() {
            String schema = """
                {
                  "$schema": "http://json-schema.org/draft-07/schema#",
                  "type": "object",
                  "properties": {
                    "http": {
                      "type": "object",
                      "oneOf": [
                        { "required": ["type"], "properties": { "type": { "const": "HTTP1" } } },
                        { "required": ["type"], "properties": { "type": { "const": "HTTP2" } } }
                      ]
                    },
                    "httpProxy": {
                      "type": "object",
                      "properties": { "mode": { "const": "SYSTEM" } }
                    }
                  }
                }
                """;

            assertThatThrownBy(() ->
                validator.validate(
                    schema,
                    """
                    {"http": {}, "httpProxy": {"mode": "WRONG"}}"""
                )
            )
                .isInstanceOf(InvalidJsonException.class)
                .hasMessageContaining("$.httpProxy.mode");
        }
    }

    @Nested
    class RealUseCases {

        @Test
        public void should_accept_valid_json_configuration_with_dependencies() throws IOException {
            String schema = Files.readString(Path.of("src/test/resources/schema_http_connector.json"));
            String configuration = """
                {
                  "ssl": {
                    "trustStore": {
                      "type": "PEM",
                      "path": "..."
                     }
                  },
                  "http": {
                    "readTimeout": 7777
                  }
                }""";
            String validate = validator.validate(schema, configuration);
            assertThatJson(validate).isEqualTo(
                """
                {"http":{"keepAliveTimeout":30000,"readTimeout":7777,"idleTimeout":60000,"connectTimeout":5000,"maxConcurrentConnections":100,"clearTextUpgrade":true,"followRedirects":false,"keepAlive":true,"pipelining":false,"propagateClientAcceptEncoding":false,"useCompression":true,"version":"HTTP_1_1"},"ssl":{"trustStore":{"path":"...","type":"PEM"},"hostnameVerifier":false,"trustAll":false}}"""
            );
        }
    }

    @Nested
    class RegexMatchTimeLimit {

        @Test
        void should_refuse_a_value_whose_pattern_match_exceeds_the_time_limit() {
            String schema = """
                {"type":"object","properties":{"v":{"type":"string","pattern":"^(a|aa){1,40}$"}}}""";
            String json = "{\"v\":\"" + "a".repeat(60) + "!\"}";

            assertTimeoutPreemptively(Duration.ofSeconds(10), () ->
                assertThatThrownBy(() -> validator.validate(schema, json))
                    .isInstanceOf(InvalidJsonException.class)
                    .hasMessageContaining("^(a|aa){1,40}$")
                    .hasMessageContaining("took longer than")
            );
        }

        @Test
        void should_refuse_a_property_name_whose_pattern_match_exceeds_the_time_limit() {
            String schema = """
                {"type":"object","patternProperties":{"^\\\\w+\\\\w+\\\\w+\\\\w+\\\\w+\\\\w+$":{"type":"string"}}}""";
            String json = "{\"" + "a".repeat(200) + "!\":\"x\"}";

            assertTimeoutPreemptively(Duration.ofSeconds(10), () ->
                assertThatThrownBy(() -> validator.validate(schema, json))
                    .isInstanceOf(InvalidJsonException.class)
                    .hasMessageContaining("took longer than")
            );
        }

        @Test
        void should_bound_the_pattern_matches_of_branch_selection_and_default_injection() {
            String slowKey = "a".repeat(60) + "!";
            String schema = """
                {"type":"object","properties":{"conf":{"type":"object","default":{"%s":"x"},"oneOf":[
                  {"type":"object","additionalProperties":false,"patternProperties":{"^(?=a)(a|aa){1,40}$":{}}},
                  {"type":"object","additionalProperties":false,"properties":{"b":{"type":"string"}}}
                ]}}}""".formatted(slowKey);

            assertTimeoutPreemptively(Duration.ofSeconds(10), () ->
                assertThatThrownBy(() -> validator.validate(schema, "{}"))
                    .isInstanceOf(InvalidJsonException.class)
                    .hasMessageContaining("took longer than")
            );
        }

        @Test
        void should_still_apply_a_pattern_that_matches_in_time() {
            String schema = """
                {"type":"object","properties":{"v":{"type":"string","pattern":"^\\\\d+(\\\\.\\\\d+)+$"}}}""";

            assertThat(validator.validate(schema, "{\"v\":\"1.2.3\"}")).isEqualTo("{\"v\":\"1.2.3\"}");
            assertThatThrownBy(() -> validator.validate(schema, "{\"v\":\"1.x\"}"))
                .isInstanceOf(InvalidJsonException.class)
                .hasMessageNotContaining("took longer than");
        }
    }
}
