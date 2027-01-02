package de.captaingoldfish.scim.sdk.common.utils;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.fasterxml.jackson.databind.node.ObjectNode;

import de.captaingoldfish.scim.sdk.common.constants.AttributeNames.RFC7643;
import de.captaingoldfish.scim.sdk.common.constants.ClassPathReferences;
import de.captaingoldfish.scim.sdk.common.constants.enums.Type;
import de.captaingoldfish.scim.sdk.common.resources.EnterpriseUser;
import de.captaingoldfish.scim.sdk.common.resources.Group;
import de.captaingoldfish.scim.sdk.common.resources.User;
import de.captaingoldfish.scim.sdk.common.resources.complex.Name;
import de.captaingoldfish.scim.sdk.common.resources.multicomplex.Email;
import de.captaingoldfish.scim.sdk.common.schemas.Schema;
import de.captaingoldfish.scim.sdk.common.schemas.SchemaAttribute;
import de.captaingoldfish.scim.sdk.common.utils.ResourceComparator.AttributeHandlingType;


/**
 * The comparison examples show the input values and the expected equality result.<br/>
 * They elide identical top-level {@code schemas} lists and mark any excerpts.
 *
 * @author Pascal Knueppel
 * @since 26.02.2024
 */
@DisplayName("Resource comparator")
public class ResourceComparatorTest implements FileReferences
{

  @DisplayName("String attributes")
  @Nested
  public class StringAttributeTests
  {

    private Schema schema;

    @BeforeEach
    public void initializeSchema()
    {
      schema = simpleValueSchema(Type.STRING);
    }

    /**
     * Uses {@code EXCLUDE} for {@code ignored}.<br/>
     * Uses {@code INCLUDE} for {@code values}.
     *
     * <pre>{@code
     * Resource A       Resource B
     * {                {
     *   "values": [      "values": [
     *     "false",         "false",
     *     "true",          "true",
     *     "false"          "false"
     *   ]                ],
     * }                  "ignored": "remote"
     *                  }
     *
     * Resource C       Resource D
     * {                {
     *   "values": [      "values": [
     *     "false",         "true",
     *     "false",         "true",
     *     "true"           "false"
     *   ]                ]
     * }                }
     *
     * Resource E
     * {
     *   "values": [
     *     "false",
     *     "true"
     *   ]
     * }
     *
     * Left and right  Expected equality
     * A and B         true
     * A and C         false
     * A and D         false
     * A and E         false
     * }</pre>
     *
     * @param mode the attribute selection mode
     */
    @DisplayName("Multi-valued strings preserve order and duplicate counts")
    @ParameterizedTest
    @EnumSource(AttributeHandlingType.class)
    public void comparesValuesInOrder(AttributeHandlingType mode)
    {
      assertMultiValuedComparison(schema, mode, "\"false\"", "\"true\"");
    }

    /**
     * Uses {@code EXCLUDE} with an empty attribute selection.<br/>
     * Uses {@code EXCLUDE} for {@code ignored}.<br/>
     * Uses {@code INCLUDE} with an empty attribute selection.<br/>
     * Uses {@code INCLUDE} for {@code values}.
     *
     * <pre>{@code
     * Resource A    Resource B
     * {}            {
     *                 "values": []
     *               }
     *
     * Resource C          Resource D
     * {                   {
     *   "values": null      "values": [
     * }                       "tag"
     *                       ]
     *                     }
     *
     * Left and right  Expected equality
     * A and B         true
     * C and B         true
     * A and C         true
     * B and D         false
     * }</pre>
     *
     * @param mode the attribute selection mode
     */
    @DisplayName("Unassigned string arrays compare equal with and without attribute selection")
    @ParameterizedTest
    @EnumSource(AttributeHandlingType.class)
    public void comparesUnassignedValuesWithAndWithoutExplicitFilters(AttributeHandlingType mode)
    {
      ResourceComparator unfiltered = new ResourceComparator(schema, List.of(), List.of(), mode);
      ResourceComparator filtered = multiValuedComparator(schema, mode);

      Assertions.assertAll(() -> assertUnassignedStringArrays(unfiltered),
                           () -> assertUnassignedStringArrays(filtered));
    }

    private void assertUnassignedStringArrays(ResourceComparator comparator)
    {
      ObjectNode absent = resource("{}");
      ObjectNode empty = resource("""
        {
          "values": []
        }
        """);
      ObjectNode explicitNull = resource("""
        {
          "values": null
        }
        """);
      ObjectNode assigned = resource("""
        {
          "values": [
            "tag"
          ]
        }
        """);

      Assertions.assertAll(() -> assertComparison(comparator, absent, empty, true, "absent and empty"),
                           () -> assertComparison(comparator, explicitNull, empty, true, "null and empty"),
                           () -> assertComparison(comparator, absent, explicitNull, true, "absent and null"),
                           () -> assertComparison(comparator, empty, assigned, false, "unassigned and assigned"));
    }

    @DisplayName("String attributes in schema extensions")
    @Nested
    public class ExtensionAttributeTests
    {

      private Schema groupSchema;

      private Schema extension;

      @BeforeEach
      public void initializeSchema()
      {
        groupSchema = new Schema(JsonHelper.loadJsonDocument(ClassPathReferences.GROUP_SCHEMA_JSON));
        extension = SchemaBuilder.builder("urn:example:custom:Extension")
                                 .attributes(groupSchema.getSchemaAttribute(RFC7643.DISPLAY_NAME),
                                             attribute("tags", Type.STRING, true))
                                 .build();
      }

      /**
       * Uses {@code INCLUDE} for {@code Extension:displayName}.<br/>
       * Expected equality is {@code false}.
       *
       * <pre>{@code
       * Left                             Right
       * {                                {
       *   "displayName": "Test group"      "displayName": "Test group",
       * }                                  "urn:example:custom:Extension": {
       *                                      "displayName": "Test group"
       *                                    }
       *                                  }
       * }</pre>
       */
      @DisplayName("Extension values are distinct from identically named core attributes")
      @Test
      public void doesNotReadAnExtensionValueFromAnIdenticallyNamedCoreAttribute()
      {
        ResourceComparator comparator = new ResourceComparator(groupSchema, List.of(extension),
                                                               List.of(extension.getSchemaAttribute(RFC7643.DISPLAY_NAME)),
                                                               AttributeHandlingType.INCLUDE);
        ObjectNode coreOnly = resource("""
          {
            "displayName": "Test group"
          }
          """);
        ObjectNode coreAndExtension = resource("""
          {
            "displayName": "Test group",
            "urn:example:custom:Extension": {
              "displayName": "Test group"
            }
          }
          """);

        assertComparison(comparator, coreOnly, coreAndExtension, false, "extension missing from one resource");
      }

      /**
       * Uses {@code EXCLUDE} for {@code displayName}.
       *
       * <pre>{@code
       * Resource A                             Resource B
       * {                                      {
       *   "displayName": "Local",                "displayName": "Remote",
       *   "urn:example:custom:Extension": {      "urn:example:custom:Extension": {
       *     "displayName": "Extension"             "displayName": "Extension"
       *   }                                      }
       * }                                      }
       *
       * Resource C
       * {
       *   "displayName": "Local",
       *   "urn:example:custom:Extension": {
       *     "displayName": "Changed"
       *   }
       * }
       *
       * Left and right  Expected equality
       * A and B         true
       * A and C         false
       * }</pre>
       */
      @DisplayName("Excluding a core attribute keeps the identically named extension attribute")
      @Test
      public void keepsSameNamedExtensionAttributeWhenCoreAttributeIsExcluded()
      {
        ResourceComparator comparator = new ResourceComparator(groupSchema, List.of(extension),
                                                               List.of(groupSchema.getSchemaAttribute(RFC7643.DISPLAY_NAME)),
                                                               AttributeHandlingType.EXCLUDE);
        ObjectNode local = resource("""
          {
            "displayName": "Local",
            "urn:example:custom:Extension": {
              "displayName": "Extension"
            }
          }
          """);
        ObjectNode sameExtension = resource("""
          {
            "displayName": "Remote",
            "urn:example:custom:Extension": {
              "displayName": "Extension"
            }
          }
          """);
        ObjectNode differentExtension = resource("""
          {
            "displayName": "Local",
            "urn:example:custom:Extension": {
              "displayName": "Changed"
            }
          }
          """);

        Assertions.assertAll(() -> assertComparison(comparator, local, sameExtension, true, "only core differs"),
                             () -> assertComparison(comparator, local, differentExtension, false, "extension differs"));
      }

      /**
       * Uses {@code INCLUDE} for {@code Extension:tags}.
       *
       * <pre>{@code
       * Resource A      Resource B
       * {               {
       *   "tags": [       "urn:example:custom:Extension": {
       *     "alpha",        "tags": [
       *     "beta"            "alpha",
       *   ]                   "beta"
       * }                   ]
       *                   }
       *                 }
       *
       * Resource C                             Resource D
       * {                                      {
       *   "urn:example:custom:Extension": {      "urn:example:custom:Extension": {}
       *     "tags": [                          }
       *       "beta",
       *       "alpha"
       *     ]
       *   }
       * }
       *
       * Left and right  Expected equality
       * A and B         true
       * A and C         false
       * A and D         false
       * }</pre>
       */
      @DisplayName("Unique extension attributes compare in flattened and namespaced form")
      @Test
      public void comparesFlattenedAndNamespacedExtensionValues()
      {
        ResourceComparator comparator = new ResourceComparator(groupSchema, List.of(extension),
                                                               List.of(extension.getSchemaAttribute("tags")),
                                                               AttributeHandlingType.INCLUDE);
        ObjectNode flat = resource("""
          {
            "tags": [
              "alpha",
              "beta"
            ]
          }
          """);
        ObjectNode namespaced = resource("""
          {
            "urn:example:custom:Extension": {
              "tags": [
                "alpha",
                "beta"
              ]
            }
          }
          """);
        ObjectNode reordered = resource("""
          {
            "urn:example:custom:Extension": {
              "tags": [
                "beta",
                "alpha"
              ]
            }
          }
          """);
        ObjectNode missing = resource("""
          {
            "urn:example:custom:Extension": {}
          }
          """);

        Assertions.assertAll(() -> assertComparison(comparator, flat, namespaced, true, "same order"),
                             () -> assertComparison(comparator, flat, reordered, false, "reordered extension values"),
                             () -> assertComparison(comparator, flat, missing, false, "extension value missing"));
      }
    }
  }

  @DisplayName("Boolean attributes")
  @Nested
  public class BooleanAttributeTests
  {

    private Schema schema;

    @BeforeEach
    public void initializeSchema()
    {
      schema = simpleValueSchema(Type.BOOLEAN);
    }

    /**
     * Uses {@code INCLUDE} for {@code values}.
     *
     * <pre>{@code
     * Resource A       Resource B
     * {                {
     *   "values": [      "values": [
     *     true,            true,
     *     false,           false,
     *     true             true
     *   ]                ],
     * }                  "ignored": "remote"
     *                  }
     *
     * Resource C       Resource D
     * {                {
     *   "values": [      "values": [
     *     true,            false,
     *     true,            false,
     *     false            true
     *   ]                ]
     * }                }
     *
     * Resource E
     * {
     *   "values": [
     *     true,
     *     false
     *   ]
     * }
     *
     * Left and right  Expected equality
     * A and B         true
     * A and C         false
     * A and D         false
     * A and E         false
     * }</pre>
     */
    @DisplayName("Multi-valued booleans preserve order and duplicate counts")
    @Test
    public void comparesValuesInOrder()
    {
      assertMultiValuedComparison(schema, AttributeHandlingType.INCLUDE, "true", "false");
    }

    /**
     * Uses {@code INCLUDE} for {@code emails}.<br/>
     * Expected equality is {@code true}.
     *
     * <pre>{@code
     * Left                                Right
     * {                                   {
     *   "emails": [                         "emails": [
     *     {                                   {
     *       "value": "a@example.test"           "value": "b@example.test",
     *     },                                    "primary": true
     *     {                                   },
     *       "value": "b@example.test",        {
     *       "primary": true                     "value": "a@example.test",
     *     }                                     "primary": false
     *   ]                                     }
     * }                                     ]
     *                                     }
     * }</pre>
     */
    @DisplayName("Omitted email primary flags default to false")
    @Test
    public void appliesThePrimaryDefaultInsideMultivaluedComplexAttributes()
    {
      Schema userSchema = new Schema(JsonHelper.loadJsonDocument(ClassPathReferences.USER_SCHEMA_JSON));
      ResourceComparator comparator = new ResourceComparator(userSchema, List.of(),
                                                             List.of(userSchema.getSchemaAttribute(RFC7643.EMAILS)),
                                                             AttributeHandlingType.INCLUDE);
      User omitted = JsonHelper.readJsonDocument("""
        {
          "emails": [
            {
              "value": "a@example.test"
            },
            {
              "value": "b@example.test",
              "primary": true
            }
          ]
        }
        """, User.class);
      User explicitFalse = JsonHelper.readJsonDocument("""
        {
          "emails": [
            {
              "value": "b@example.test",
              "primary": true
            },
            {
              "value": "a@example.test",
              "primary": false
            }
          ]
        }
        """, User.class);

      assertComparison(comparator, omitted, explicitFalse, true, "default false");
    }
  }

  @DisplayName("Integer attributes")
  @Nested
  public class IntegerAttributeTests
  {

    private Schema schema;

    @BeforeEach
    public void initializeSchema()
    {
      schema = simpleValueSchema(Type.INTEGER);
    }

    /**
     * Uses {@code INCLUDE} for {@code values}.
     *
     * <pre>{@code
     * Resource A               Resource B
     * {                        {
     *   "values": [              "values": [
     *     9007199254740992,        9007199254740992,
     *     9007199254740993,        9007199254740993,
     *     9007199254740992         9007199254740992
     *   ]                        ],
     * }                          "ignored": "remote"
     *                          }
     *
     * Resource C               Resource D
     * {                        {
     *   "values": [              "values": [
     *     9007199254740992,        9007199254740993,
     *     9007199254740992,        9007199254740993,
     *     9007199254740993         9007199254740992
     *   ]                        ]
     * }                        }
     *
     * Resource E
     * {
     *   "values": [
     *     9007199254740992,
     *     9007199254740993
     *   ]
     * }
     *
     * Left and right  Expected equality
     * A and B         true
     * A and C         false
     * A and D         false
     * A and E         false
     * }</pre>
     */
    @DisplayName("Multi-valued integers preserve order and duplicate counts")
    @Test
    public void comparesValuesInOrder()
    {
      assertMultiValuedComparison(schema, AttributeHandlingType.INCLUDE, "9007199254740992", "9007199254740993");
    }
  }

  @DisplayName("Decimal attributes")
  @Nested
  public class DecimalAttributeTests
  {

    private Schema schema;

    @BeforeEach
    public void initializeSchema()
    {
      SchemaAttribute items = attribute("items",
                                        Type.COMPLEX,
                                        true,
                                        attribute("weight", Type.DECIMAL, false),
                                        attribute("scores", Type.DECIMAL, true),
                                        attribute("label", Type.STRING, false),
                                        attribute("description", Type.STRING, false));
      SchemaAttribute profile = attribute("profile", Type.COMPLEX, false, attribute("scores", Type.DECIMAL, true));
      schema = SchemaBuilder.builder("urn:example:custom:Decimal")
                            .attributes(attribute("values", Type.DECIMAL, true),
                                        attribute("ignored", Type.STRING, false),
                                        items,
                                        profile)
                            .build();
    }

    /**
     * Uses {@code INCLUDE} for {@code values}.
     *
     * <pre>{@code
     * Resource A       Resource B
     * {                {
     *   "values": [      "values": [
     *     12.5,            12.5,
     *     13.5,            13.5,
     *     12.5             12.5
     *   ]                ],
     * }                  "ignored": "remote"
     *                  }
     *
     * Resource C       Resource D
     * {                {
     *   "values": [      "values": [
     *     12.5,            13.5,
     *     12.5,            13.5,
     *     13.5             12.5
     *   ]                ]
     * }                }
     *
     * Resource E
     * {
     *   "values": [
     *     12.5,
     *     13.5
     *   ]
     * }
     *
     * Left and right  Expected equality
     * A and B         true
     * A and C         false
     * A and D         false
     * A and E         false
     * }</pre>
     */
    @DisplayName("Multi-valued decimals preserve order and duplicate counts")
    @Test
    public void comparesValuesInOrder()
    {
      assertMultiValuedComparison(schema, AttributeHandlingType.INCLUDE, "12.5", "13.5");
    }

    /**
     * Uses {@code INCLUDE} for {@code items}.
     *
     * <pre>{@code
     * Resource A           Resource B
     * {                    {
     *   "items": [           "items": [
     *     {                    {
     *       "weight": 1          "weight": 2.0,
     *     },                     "label": null
     *     {                    },
     *       "weight": 1        {
     *     },                     "weight": 1.0
     *     {                    },
     *       "weight": 2        {
     *     }                      "weight": 1.0
     *   ]                      }
     * }                      ]
     *                      }
     *
     * Resource C
     * {
     *   "items": [
     *     {
     *       "weight": 2.0
     *     },
     *     {
     *       "weight": 2.0
     *     },
     *     {
     *       "weight": 1.0
     *     }
     *   ]
     * }
     *
     * Left and right  Expected equality
     * A and B         true
     * A and C         false
     * }</pre>
     */
    @DisplayName("Array comparison matches numeric values and preserves duplicate counts")
    @Test
    public void testCompareMultiValuedNumbersWithDuplicates()
    {
      SchemaAttribute itemsAttribute = schema.getSchemaAttribute("items");
      ResourceComparator resourceComparator = new ResourceComparator(schema, Collections.emptyList(),
                                                                     Collections.singletonList(itemsAttribute),
                                                                     ResourceComparator.AttributeHandlingType.INCLUDE);

      ObjectNode resource = (ObjectNode)JsonHelper.readJsonDocument("""
        {
          "items": [
            {
              "weight": 1
            },
            {
              "weight": 1
            },
            {
              "weight": 2
            }
          ]
        }
        """);
      ObjectNode equalResource = (ObjectNode)JsonHelper.readJsonDocument("""
        {
          "items": [
            {
              "weight": 2.0,
              "label": null
            },
            {
              "weight": 1.0
            },
            {
              "weight": 1.0
            }
          ]
        }
        """);
      ObjectNode differentResource = (ObjectNode)JsonHelper.readJsonDocument("""
        {
          "items": [
            {
              "weight": 2.0
            },
            {
              "weight": 2.0
            },
            {
              "weight": 1.0
            }
          ]
        }
        """);

      Assertions.assertTrue(resourceComparator.equals(resource, equalResource));
      Assertions.assertTrue(resourceComparator.equals(equalResource, resource));
      Assertions.assertFalse(resourceComparator.equals(resource, differentResource));
      Assertions.assertFalse(resourceComparator.equals(differentResource, resource));
    }

    /**
     * Uses {@code EXCLUDE} for {@code items.description}.<br/>
     * Uses {@code INCLUDE} for {@code items.scores}.
     *
     * <pre>{@code
     * Resource A                      Resource B
     * {                               {
     *   "items": [                      "items": [
     *     {                               {
     *       "description": "local"          "scores": [],
     *     }                                 "description": "remote"
     *   ]                                 }
     * }                                 ]
     *                                 }
     *
     * Resource C              Resource D
     * {                       {
     *   "items": [              "items": [
     *     {                       {
     *       "scores": null          "scores": [
     *     }                           1
     *   ]                           ]
     * }                           }
     *                           ]
     *                         }
     *
     * Left and right  Expected equality
     * A and B         true
     * C and B         true
     * A and C         true
     * A and D         false
     * }</pre>
     *
     * @param mode the attribute selection mode
     */
    @DisplayName("Unassigned multi-valued decimal subattributes compare equal")
    @ParameterizedTest
    @EnumSource(AttributeHandlingType.class)
    public void comparesUnassignedSubattributesInsideMultivaluedComplexAttributes(AttributeHandlingType mode)
    {
      SchemaAttribute items = schema.getSchemaAttribute("items");
      List<SchemaAttribute> selection = AttributeHandlingType.INCLUDE.equals(mode)
        ? List.of(items.getSubAttribute("scores")) : List.of(items.getSubAttribute("description"));
      ResourceComparator comparator = new ResourceComparator(schema, List.of(), selection, mode);
      ObjectNode absent = resource("""
        {
          "items": [
            {
              "description": "local"
            }
          ]
        }
        """);
      ObjectNode empty = resource("""
        {
          "items": [
            {
              "scores": [],
              "description": "remote"
            }
          ]
        }
        """);
      ObjectNode explicitNull = resource("""
        {
          "items": [
            {
              "scores": null
            }
          ]
        }
        """);
      ObjectNode assigned = resource("""
        {
          "items": [
            {
              "scores": [
                1
              ]
            }
          ]
        }
        """);

      Assertions.assertAll(() -> Assertions.assertTrue(comparator.equals(absent, empty), "absent and empty"),
                           () -> Assertions.assertTrue(comparator.equals(explicitNull, empty), "null and empty"),
                           () -> Assertions.assertTrue(comparator.equals(absent, explicitNull), "absent and null"),
                           () -> Assertions.assertFalse(comparator.equals(absent, assigned), "absent and assigned"));
    }

    /**
     * Uses {@code EXCLUDE} for {@code items.description}.<br/>
     * Uses {@code INCLUDE} for {@code items.weight}, {@code items.scores}.
     *
     * <pre>{@code
     * Resource A                      Resource B
     * {                               {
     *   "items": [                      "items": [
     *     {                               {
     *       "weight": 1,                    "weight": 2.0,
     *       "scores": [                     "scores": [
     *         3,                              5.0
     *         3,                            ]
     *         4                           },
     *       ],                            {
     *       "description": "local"          "weight": 1.0,
     *     },                                "scores": [
     *     {                                   3.0,
     *       "weight": 2,                      3.0,
     *       "scores": [                       4
     *         5                             ],
     *       ]                               "description": "remote"
     *     }                               }
     *   ]                               ]
     * }                               }
     *
     * Resource C                       Resource D
     * {                                {
     *   "items": [                       "items": [
     *     {                                {
     *       "weight": 2.0,                   "weight": 2.0,
     *       "scores": [                      "scores": [
     *         5.0                              5.0
     *       ]                                ]
     *     },                               },
     *     {                                {
     *       "weight": 1.0,                   "weight": 1.0,
     *       "scores": [                      "scores": [
     *         4.0,                             3.0,
     *         3.0,                             4.0,
     *         3                                4
     *       ],                               ],
     *       "description": "remote"          "description": "remote"
     *     }                                }
     *   ]                                ]
     * }                                }
     *
     * Left and right  Expected equality
     * A and B         true
     * A and C         false
     * A and D         false
     * }</pre>
     *
     * @param mode the attribute selection mode
     */
    @DisplayName("Decimal scores keep their order inside unordered complex arrays")
    @ParameterizedTest
    @EnumSource(AttributeHandlingType.class)
    public void comparesMultiValuedSubattributesOfComplexArrays(AttributeHandlingType mode)
    {
      SchemaAttribute items = schema.getSchemaAttribute("items");
      List<SchemaAttribute> selection = AttributeHandlingType.INCLUDE.equals(mode)
        ? List.of(items.getSubAttribute("weight"), items.getSubAttribute("scores"))
        : List.of(items.getSubAttribute("description"));
      ResourceComparator comparator = new ResourceComparator(schema, List.of(), selection, mode);
      ObjectNode first = resource("""
        {
          "items": [
            {
              "weight": 1,
              "scores": [
                3,
                3,
                4
              ],
              "description": "local"
            },
            {
              "weight": 2,
              "scores": [
                5
              ]
            }
          ]
        }
        """);
      ObjectNode reorderedItems = resource("""
        {
          "items": [
            {
              "weight": 2.0,
              "scores": [
                5.0
              ]
            },
            {
              "weight": 1.0,
              "scores": [
                3.0,
                3.0,
                4
              ],
              "description": "remote"
            }
          ]
        }
        """);
      ObjectNode reorderedScores = resource("""
        {
          "items": [
            {
              "weight": 2.0,
              "scores": [
                5.0
              ]
            },
            {
              "weight": 1.0,
              "scores": [
                4.0,
                3.0,
                3
              ],
              "description": "remote"
            }
          ]
        }
        """);
      ObjectNode differentCounts = resource("""
        {
          "items": [
            {
              "weight": 2.0,
              "scores": [
                5.0
              ]
            },
            {
              "weight": 1.0,
              "scores": [
                3.0,
                4.0,
                4
              ],
              "description": "remote"
            }
          ]
        }
        """);

      Assertions.assertAll(() -> assertComparison(comparator, first, reorderedItems, true, "reordered complex entries"),
                           () -> assertComparison(comparator,
                                                  first,
                                                  reorderedScores,
                                                  false,
                                                  "reordered decimal scores"),
                           () -> assertComparison(comparator,
                                                  first,
                                                  differentCounts,
                                                  false,
                                                  "different nested duplicate counts"));
    }

    /**
     * Uses {@code INCLUDE} for {@code profile.scores}.
     *
     * <pre>{@code
     * Resource A         Resource B
     * {                  {
     *   "profile": {}      "profile": {
     * }                      "scores": []
     *                      }
     *                    }
     *
     * Resource C         Resource D
     * {                  {
     *   "profile": {       "profile": {
     *     "scores": [        "scores": [
     *       1,                 1.0,
     *       2.5                2.5
     *     ]                  ]
     *   }                  }
     * }                  }
     *
     * Resource E
     * {
     *   "profile": {
     *     "scores": [
     *       2.5,
     *       1.0
     *     ]
     *   }
     * }
     *
     * Left and right  Expected equality
     * A and B         true
     * C and D         true
     * C and E         false
     * A and C         false
     * }</pre>
     */
    @DisplayName("Decimal arrays inside a single complex value use the same comparison rules")
    @Test
    public void comparesMultiValuedSubattributesOfSingularComplexAttributes()
    {
      SchemaAttribute scores = schema.getSchemaAttribute("profile").getSubAttribute("scores");
      ResourceComparator comparator = new ResourceComparator(schema, List.of(), List.of(scores),
                                                             AttributeHandlingType.INCLUDE);
      ObjectNode absent = resource("""
        {
          "profile": {}
        }
        """);
      ObjectNode empty = resource("""
        {
          "profile": {
            "scores": []
          }
        }
        """);
      ObjectNode assigned = resource("""
        {
          "profile": {
            "scores": [
              1,
              2.5
            ]
          }
        }
        """);
      ObjectNode equivalent = resource("""
        {
          "profile": {
            "scores": [
              1.0,
              2.50
            ]
          }
        }
        """);
      ObjectNode reordered = resource("""
        {
          "profile": {
            "scores": [
              2.50,
              1.0
            ]
          }
        }
        """);

      Assertions.assertAll(() -> assertComparison(comparator, absent, empty, true, "unassigned scores"),
                           () -> assertComparison(comparator, assigned, equivalent, true, "equivalent scores in order"),
                           () -> assertComparison(comparator, assigned, reordered, false, "reordered scores"),
                           () -> assertComparison(comparator, absent, assigned, false, "assigned scores"));
    }
  }

  @DisplayName("Date-time attributes")
  @Nested
  public class DateTimeAttributeTests
  {

    private Schema schema;

    @BeforeEach
    public void initializeSchema()
    {
      schema = simpleValueSchema(Type.DATE_TIME);
    }

    /**
     * Uses {@code INCLUDE} for {@code values}.
     *
     * <pre>{@code
     * Resource A                     Resource B
     * {                              {
     *   "values": [                    "values": [
     *     "2026-01-01T10:00:00Z",        "2026-01-01T10:00:00Z",
     *     "2026-01-01T10:30:00Z",        "2026-01-01T10:30:00Z",
     *     "2026-01-01T10:00:00Z"         "2026-01-01T10:00:00Z"
     *   ]                              ],
     * }                                "ignored": "remote"
     *                                }
     *
     * Resource C                     Resource D
     * {                              {
     *   "values": [                    "values": [
     *     "2026-01-01T10:00:00Z",        "2026-01-01T10:30:00Z",
     *     "2026-01-01T10:00:00Z",        "2026-01-01T10:30:00Z",
     *     "2026-01-01T10:30:00Z"         "2026-01-01T10:00:00Z"
     *   ]                              ]
     * }                              }
     *
     * Resource E
     * {
     *   "values": [
     *     "2026-01-01T10:00:00Z",
     *     "2026-01-01T10:30:00Z"
     *   ]
     * }
     *
     * Left and right  Expected equality
     * A and B         true
     * A and C         false
     * A and D         false
     * A and E         false
     * }</pre>
     */
    @DisplayName("Multi-valued date-time values preserve order and duplicate counts")
    @Test
    public void comparesValuesInOrder()
    {
      assertMultiValuedComparison(schema,
                                  AttributeHandlingType.INCLUDE,
                                  "\"2026-01-01T10:00:00Z\"",
                                  "\"2026-01-01T10:30:00Z\"");
    }
  }

  @DisplayName("Binary attributes")
  @Nested
  public class BinaryAttributeTests
  {

    private Schema schema;

    @BeforeEach
    public void initializeSchema()
    {
      schema = simpleValueSchema(Type.BINARY);
    }

    /**
     * Uses {@code INCLUDE} for {@code values}.
     *
     * <pre>{@code
     * Resource A       Resource B
     * {                {
     *   "values": [      "values": [
     *     "YQ==",          "YQ==",
     *     "Yg==",          "Yg==",
     *     "YQ=="           "YQ=="
     *   ]                ],
     * }                  "ignored": "remote"
     *                  }
     *
     * Resource C       Resource D
     * {                {
     *   "values": [      "values": [
     *     "YQ==",          "Yg==",
     *     "YQ==",          "Yg==",
     *     "Yg=="           "YQ=="
     *   ]                ]
     * }                }
     *
     * Resource E
     * {
     *   "values": [
     *     "YQ==",
     *     "Yg=="
     *   ]
     * }
     *
     * Left and right  Expected equality
     * A and B         true
     * A and C         false
     * A and D         false
     * A and E         false
     * }</pre>
     */
    @DisplayName("Multi-valued binary values preserve order and duplicate counts")
    @Test
    public void comparesValuesInOrder()
    {
      assertMultiValuedComparison(schema, AttributeHandlingType.INCLUDE, "\"YQ==\"", "\"Yg==\"");
    }
  }

  @DisplayName("Reference attributes")
  @Nested
  public class ReferenceAttributeTests
  {

    private Schema schema;

    @BeforeEach
    public void initializeSchema()
    {
      schema = simpleValueSchema(Type.REFERENCE);
    }

    /**
     * Uses {@code INCLUDE} for {@code values}.
     *
     * <pre>{@code
     * Resource A                       Resource B
     * {                                {
     *   "values": [                      "values": [
     *     "https://example.test/1",        "https://example.test/1",
     *     "https://example.test/2",        "https://example.test/2",
     *     "https://example.test/1"         "https://example.test/1"
     *   ]                                ],
     * }                                  "ignored": "remote"
     *                                  }
     *
     * Resource C                       Resource D
     * {                                {
     *   "values": [                      "values": [
     *     "https://example.test/1",        "https://example.test/2",
     *     "https://example.test/1",        "https://example.test/2",
     *     "https://example.test/2"         "https://example.test/1"
     *   ]                                ]
     * }                                }
     *
     * Resource E
     * {
     *   "values": [
     *     "https://example.test/1",
     *     "https://example.test/2"
     *   ]
     * }
     *
     * Left and right  Expected equality
     * A and B         true
     * A and C         false
     * A and D         false
     * A and E         false
     * }</pre>
     */
    @DisplayName("Multi-valued references preserve order and duplicate counts")
    @Test
    public void comparesValuesInOrder()
    {
      assertMultiValuedComparison(schema,
                                  AttributeHandlingType.INCLUDE,
                                  "\"https://example.test/1\"",
                                  "\"https://example.test/2\"");
    }
  }

  @DisplayName("Attributes of type any")
  @Nested
  public class AnyAttributeTests
  {

    private static final String FIRST_VALUE = """
      {
        "items": [
          1,
          true
        ]
      }
      """;

    private static final String SECOND_VALUE = """
      {
        "items": [
          2,
          true
        ]
      }
      """;

    private Schema schema;

    @BeforeEach
    public void initializeSchema()
    {
      schema = SchemaBuilder.builder("urn:example:custom:any")
                            .attributes(attribute("value", Type.ANY, false),
                                        attribute("values", Type.ANY, true),
                                        attribute("ignored", Type.STRING, false))
                            .build();
    }

    /**
     * Uses {@code INCLUDE} for {@code values}.
     *
     * <pre>{@code
     * Resource A          Resource B
     * {                   {
     *   "values": [         "values": [
     *     {                   {
     *       "items": [          "items": [
     *         1,                  1,
     *         true                true
     *       ]                   ]
     *     },                  },
     *     {                   {
     *       "items": [          "items": [
     *         2,                  2,
     *         true                true
     *       ]                   ]
     *     },                  },
     *     {                   {
     *       "items": [          "items": [
     *         1,                  1,
     *         true                true
     *       ]                   ]
     *     }                   }
     *   ]                   ],
     * }                     "ignored": "remote"
     *                     }
     *
     * Resource C          Resource D
     * {                   {
     *   "values": [         "values": [
     *     {                   {
     *       "items": [          "items": [
     *         1,                  2,
     *         true                true
     *       ]                   ]
     *     },                  },
     *     {                   {
     *       "items": [          "items": [
     *         1,                  2,
     *         true                true
     *       ]                   ]
     *     },                  },
     *     {                   {
     *       "items": [          "items": [
     *         2,                  1,
     *         true                true
     *       ]                   ]
     *     }                   }
     *   ]                   ]
     * }                   }
     *
     * Resource E
     * {
     *   "values": [
     *     {
     *       "items": [
     *         1,
     *         true
     *       ]
     *     },
     *     {
     *       "items": [
     *         2,
     *         true
     *       ]
     *     }
     *   ]
     * }
     *
     * Left and right  Expected equality
     * A and B         true
     * A and C         false
     * A and D         false
     * A and E         false
     * }</pre>
     */
    @DisplayName("Multi-valued json values preserve order and duplicate counts")
    @Test
    public void comparesValuesInOrder()
    {
      assertMultiValuedComparison(schema, AttributeHandlingType.INCLUDE, FIRST_VALUE, SECOND_VALUE);
    }

    /**
     * Uses {@code INCLUDE} for {@code values}.
     *
     * <pre>{@code
     * Resource A               Resource B
     * {                        {
     *   "values": [              "values": [
     *     {                        {
     *       "scores": [              "active": true,
     *         1,                     "scores": [
     *         2                        1.0,
     *       ],                         2.0
     *       "active": true           ]
     *     },                       },
     *     {                        {
     *       "key": "second"          "key": "second"
     *     }                        }
     *   ]                        ]
     * }                        }
     *
     * Resource C               Resource D
     * {                        {
     *   "values": [              "values": [
     *     {                        {
     *       "key": "second"          "active": true,
     *     },                         "scores": [
     *     {                            2,
     *       "active": true,            1
     *       "scores": [              ]
     *         1.0,                 },
     *         2.0                  {
     *       ]                        "key": "second"
     *     }                        }
     *   ]                        ]
     * }                        }
     *
     * Left and right  Expected equality
     * A and B         true
     * A and C         false
     * A and D         false
     * }</pre>
     */
    @DisplayName("Any values preserve array order and ignore object field order")
    @Test
    public void comparesJsonValuesRecursively()
    {
      ResourceComparator comparator = multiValuedComparator(schema, AttributeHandlingType.INCLUDE);
      ObjectNode first = resource("""
        {
          "values": [
            {
              "scores": [
                1,
                2
              ],
              "active": true
            },
            {
              "key": "second"
            }
          ]
        }
        """);
      ObjectNode equivalent = resource("""
        {
          "values": [
            {
              "active": true,
              "scores": [
                1.0,
                2.0
              ]
            },
            {
              "key": "second"
            }
          ]
        }
        """);
      ObjectNode reorderedValues = resource("""
        {
          "values": [
            {
              "key": "second"
            },
            {
              "active": true,
              "scores": [
                1.0,
                2.0
              ]
            }
          ]
        }
        """);
      ObjectNode reorderedScores = resource("""
        {
          "values": [
            {
              "active": true,
              "scores": [
                2,
                1
              ]
            },
            {
              "key": "second"
            }
          ]
        }
        """);

      Assertions.assertAll(() -> assertComparison(comparator, first, equivalent, true, "reordered object fields"),
                           () -> assertComparison(comparator, first, reorderedValues, false, "reordered any values"),
                           () -> assertComparison(comparator,
                                                  first,
                                                  reorderedScores,
                                                  false,
                                                  "reordered embedded JSON array"));
    }

    /**
     * Uses {@code INCLUDE} for {@code value}.<br/>
     * Expected equality is {@code false}.
     *
     * <pre>{@code
     * Left    Right
     * {}      {
     *           "value": []
     *         }
     * }</pre>
     */
    @DisplayName("An empty JSON array is an assigned value for a single any attribute")
    @Test
    public void distinguishesEmptyJsonArrayFromAnUnassignedSingleValue()
    {
      ResourceComparator comparator = new ResourceComparator(schema, List.of(),
                                                             List.of(schema.getSchemaAttribute("value")),
                                                             AttributeHandlingType.INCLUDE);
      ObjectNode emptyArray = resource("""
        {
          "value": []
        }
        """);
      assertComparison(comparator, resource("{}"), emptyArray, false, "empty single value");
    }
  }

  @DisplayName("Complex attributes")
  @Nested
  public class ComplexAttributeTests
  {

    private Schema groupSchema;

    @BeforeEach
    public void initializeSchema()
    {
      groupSchema = new Schema(JsonHelper.loadJsonDocument(ClassPathReferences.GROUP_SCHEMA_JSON));
    }

    /**
     * Uses {@code EXCLUDE} for {@code members.display}, {@code members.$ref}, {@code members.type}.
     *
     * <pre>{@code
     * Resource A                       Resource B
     * {                                {
     *   "displayName": "Test group"      "displayName": "Test group",
     * }                                  "members": []
     *                                  }
     *
     * Resource C
     * {
     *   "displayName": "Test group",
     *   "members": null
     * }
     *
     * Left and right  Expected equality
     * A and B         true
     * A and C         true
     * }</pre>
     *
     * @param remoteMembers the JSON value of the remote group's members attribute
     */
    @DisplayName("Groups with unassigned members are equal")
    @ParameterizedTest
    @ValueSource(strings = {"[]", "null"})
    public void testUnassignedGroupMembersAreEqual(String remoteMembers)
    {
      SchemaAttribute membersAttribute = groupSchema.getSchemaAttribute(RFC7643.MEMBERS);
      ResourceComparator resourceComparator = new ResourceComparator(groupSchema, Collections.emptyList(),
                                                                     Collections.emptyList(),
                                                                     ResourceComparator.AttributeHandlingType.EXCLUDE);
      resourceComparator.addAttributes(membersAttribute.getSubAttribute(RFC7643.DISPLAY),
                                       membersAttribute.getSubAttribute(RFC7643.REF),
                                       membersAttribute.getSubAttribute(RFC7643.TYPE));

      Group localGroup = Group.builder().displayName("Test group").members(Collections.emptyList()).build();
      Group remoteGroup = JsonHelper.readJsonDocument("""
        {
          "displayName": "Test group",
          "members": %s
        }
        """.formatted(remoteMembers), Group.class);

      Assertions.assertTrue(localGroup.getMembers().isEmpty());
      Assertions.assertTrue(remoteGroup.getMembers().isEmpty());
      Assertions.assertTrue(resourceComparator.equals(localGroup, remoteGroup));
      Assertions.assertTrue(resourceComparator.equals(remoteGroup, localGroup));
    }

    /**
     * Uses {@code EXCLUDE} for {@code members.display}, {@code members.$ref}, {@code members.type}.<br/>
     * Uses {@code INCLUDE} for {@code members.value}.
     *
     * <pre>{@code
     * Resource A                  Resource B
     * {                           {
     *   "displayName": "Team",      "displayName": "Team",
     *   "members": [                "members": [
     *     {                           {
     *       "value": "a"                "value": "b",
     *     },                            "type": "User",
     *     {                             "$ref": "https://example.test/Users/b"
     *       "value": "b"              },
     *     },                          {
     *     {                             "value": "b",
     *       "value": "b"                "display": "Name B"
     *     }                           },
     *   ]                             {
     * }                                 "value": "a",
     *                                   "type": "User"
     *                                 }
     *                               ]
     *                             }
     *
     * Resource C                  Resource D
     * {                           {
     *   "displayName": "Team",      "displayName": "Team",
     *   "members": [                "members": [
     *     {                           {
     *       "value": "b"                "value": "a"
     *     },                          },
     *     {                           {
     *       "value": "b"                "value": "b"
     *     },                          }
     *     {                         ]
     *       "value": "c"          }
     *     }
     *   ]
     * }
     *
     * Left and right  Expected equality
     * A and B         true
     * A and C         false
     * A and D         false
     * }</pre>
     *
     * @param mode the attribute selection mode
     */
    @DisplayName("Member ID comparison ignores excluded metadata and keeps member counts")
    @ParameterizedTest
    @EnumSource(AttributeHandlingType.class)
    public void comparesGroupMemberIdsWithAttributeSelection(AttributeHandlingType mode)
    {
      SchemaAttribute members = groupSchema.getSchemaAttribute(RFC7643.MEMBERS);
      List<SchemaAttribute> selection = AttributeHandlingType.INCLUDE.equals(mode)
        ? List.of(members.getSubAttribute(RFC7643.VALUE))
        : List.of(members.getSubAttribute(RFC7643.DISPLAY),
                  members.getSubAttribute(RFC7643.REF),
                  members.getSubAttribute(RFC7643.TYPE));
      ResourceComparator comparator = new ResourceComparator(groupSchema, List.of(), selection, mode);
      ObjectNode local = resource("""
        {
          "displayName": "Team",
          "members": [
            {
              "value": "a"
            },
            {
              "value": "b"
            },
            {
              "value": "b"
            }
          ]
        }
        """);
      ObjectNode sameMembers = resource("""
        {
          "displayName": "Team",
          "members": [
            {
              "value": "b",
              "type": "User",
              "$ref": "https://example.test/Users/b"
            },
            {
              "value": "b",
              "display": "Name B"
            },
            {
              "value": "a",
              "type": "User"
            }
          ]
        }
        """);
      ObjectNode differentMember = resource("""
        {
          "displayName": "Team",
          "members": [
            {
              "value": "b"
            },
            {
              "value": "b"
            },
            {
              "value": "c"
            }
          ]
        }
        """);
      ObjectNode differentCount = resource("""
        {
          "displayName": "Team",
          "members": [
            {
              "value": "a"
            },
            {
              "value": "b"
            }
          ]
        }
        """);

      Assertions.assertAll(() -> assertComparison(comparator, local, sameMembers, true, "ignored member metadata"),
                           () -> assertComparison(comparator, local, differentMember, false, "different member ID"),
                           () -> assertComparison(comparator, local, differentCount, false, "different member count"));
    }

    /**
     * Uses {@code INCLUDE} for {@code members.value}.
     *
     * <pre>{@code
     * Resource A                 Resource B
     * {                          {
     *   "members": [               "members": [
     *     {                          {
     *       "value": "shared"          "value": "Aa"
     *     },                         },
     *     {                          {
     *       "value": "Aa"              "value": "shared"
     *     }                          }
     *   ]                          ]
     * }                          }
     *
     * Resource C
     * {
     *   "members": [
     *     {
     *       "value": "BB"
     *     },
     *     {
     *       "value": "shared"
     *     }
     *   ]
     * }
     *
     * Left and right  Expected equality
     * A and B         true
     * A and C         false
     * }</pre>
     */
    @DisplayName("Distinct member IDs with the same hash remain different in complex arrays")
    @Test
    public void distinguishesMemberIdsWithMatchingHashes()
    {
      SchemaAttribute value = groupSchema.getSchemaAttribute(RFC7643.MEMBERS).getSubAttribute(RFC7643.VALUE);
      ResourceComparator comparator = new ResourceComparator(groupSchema, List.of(), List.of(value),
                                                             AttributeHandlingType.INCLUDE);
      ObjectNode first = resource("""
        {
          "members": [
            {
              "value": "shared"
            },
            {
              "value": "Aa"
            }
          ]
        }
        """);
      ObjectNode equal = resource("""
        {
          "members": [
            {
              "value": "Aa"
            },
            {
              "value": "shared"
            }
          ]
        }
        """);
      ObjectNode collision = resource("""
        {
          "members": [
            {
              "value": "BB"
            },
            {
              "value": "shared"
            }
          ]
        }
        """);

      Assertions.assertEquals("Aa".hashCode(), "BB".hashCode());
      Assertions.assertAll(() -> assertComparison(comparator, first, equal, true, "reordered members"),
                           () -> assertComparison(comparator, first, collision, false, "colliding member IDs"));
    }

    /**
     * Uses {@code INCLUDE} for {@code members}.<br/>
     * Expected equality is {@code false}.
     *
     * <pre>{@code
     * Left                  Right
     * {                     {
     *   "members": [          "members": [
     *     {                     {
     *       "value": "a"          "value": "a",
     *     }                       "type": "User",
     *   ]                         "$ref": "https://example.test/Users/a"
     * }                         }
     *                         ]
     *                       }
     * }</pre>
     */
    @DisplayName("Selecting the whole members attribute includes its metadata")
    @Test
    public void comparesMetadataWhenAllMemberAttributesAreSelected()
    {
      ResourceComparator comparator = new ResourceComparator(groupSchema, List.of(),
                                                             List.of(groupSchema.getSchemaAttribute(RFC7643.MEMBERS)),
                                                             AttributeHandlingType.INCLUDE);
      ObjectNode local = resource("""
        {
          "members": [
            {
              "value": "a"
            }
          ]
        }
        """);
      ObjectNode remote = resource("""
        {
          "members": [
            {
              "value": "a",
              "type": "User",
              "$ref": "https://example.test/Users/a"
            }
          ]
        }
        """);
      assertComparison(comparator, local, remote, false, "selected member metadata");
    }

    /**
     * Uses {@code INCLUDE} for {@code name}.<br/>
     * Expected equality is {@code true}.
     *
     * <pre>{@code
     * Left                       Right
     * {                          {
     *   "name": {                  "NAME": {
     *     "givenName": "Test"        "GIVENNAME": "Test"
     *   }                          }
     * }                          }
     * }</pre>
     */
    @DisplayName("User name attribute and subattribute names are case-insensitive")
    @Test
    public void resolvesAttributeNamesWithoutDependingOnCase()
    {
      Schema userSchema = new Schema(JsonHelper.loadJsonDocument(ClassPathReferences.USER_SCHEMA_JSON));
      ResourceComparator comparator = new ResourceComparator(userSchema, List.of(),
                                                             List.of(userSchema.getSchemaAttribute(RFC7643.NAME)),
                                                             AttributeHandlingType.INCLUDE);
      ObjectNode lowerCase = resource("""
        {
          "name": {
            "givenName": "Test"
          }
        }
        """);
      ObjectNode upperCase = resource("""
        {
          "NAME": {
            "GIVENNAME": "Test"
          }
        }
        """);

      Assertions.assertTrue(comparator.equals(lowerCase, upperCase));
    }
  }

  private static Schema simpleValueSchema(Type type)
  {
    return SchemaBuilder.builder("urn:example:custom:" + type.getValue())
                        .attributes(attribute("values", type, true), attribute("ignored", Type.STRING, false))
                        .build();
  }

  private static ResourceComparator multiValuedComparator(Schema schema, AttributeHandlingType mode)
  {
    String selected = AttributeHandlingType.INCLUDE.equals(mode) ? "values" : "ignored";
    return new ResourceComparator(schema, List.of(), List.of(schema.getSchemaAttribute(selected)), mode);
  }

  private static void assertMultiValuedComparison(Schema schema,
                                                  AttributeHandlingType mode,
                                                  String firstValue,
                                                  String secondValue)
  {
    ResourceComparator comparator = multiValuedComparator(schema, mode);
    ObjectNode first = resource("""
      {
        "values": [
          %s,
          %s,
          %s
        ]
      }
      """.formatted(firstValue, secondValue, firstValue));
    ObjectNode sameOrder = first.deepCopy().put("ignored", "remote");
    ObjectNode reordered = resource("""
      {
        "values": [
          %s,
          %s,
          %s
        ]
      }
      """.formatted(firstValue, firstValue, secondValue));
    ObjectNode differentMultiplicity = resource("""
      {
        "values": [
          %s,
          %s,
          %s
        ]
      }
      """.formatted(secondValue, secondValue, firstValue));
    ObjectNode differentLength = resource("""
      {
        "values": [
          %s,
          %s
        ]
      }
      """.formatted(firstValue, secondValue));

    Assertions.assertAll(() -> assertComparison(comparator, first, sameOrder, true, "same order with ignored metadata"),
                         () -> assertComparison(comparator, first, reordered, false, "reordered values"),
                         () -> assertComparison(comparator,
                                                first,
                                                differentMultiplicity,
                                                false,
                                                "different duplicates"),
                         () -> assertComparison(comparator, first, differentLength, false, "different lengths"));
  }

  private static void assertComparison(ResourceComparator comparator,
                                       ObjectNode left,
                                       ObjectNode right,
                                       boolean expected,
                                       String description)
  {
    Assertions.assertAll(description,
                         () -> Assertions.assertEquals(expected, comparator.equals(left, right), "left to right"),
                         () -> Assertions.assertEquals(expected, comparator.equals(right, left), "right to left"));
  }

  private static SchemaAttribute attribute(String name, Type type, boolean multiValued, SchemaAttribute... children)
  {
    return SchemaAttributeBuilder.builder()
                                 .name(name)
                                 .type(type)
                                 .description(name)
                                 .multivalued(multiValued)
                                 .subAttributes(children)
                                 .build();
  }

  private static ObjectNode resource(String json)
  {
    return (ObjectNode)JsonHelper.readJsonDocument(json);
  }

  @DisplayName("No Values in attributes-member")
  @Nested
  class EmptyAttributesTests
  {

    private Schema userSchema;

    private Schema enterpriseUserSchema;

    private ResourceComparator resourceComparator;

    @BeforeEach
    public void initializeComparator()
    {
      userSchema = new Schema(JsonHelper.loadJsonDocument(ClassPathReferences.USER_SCHEMA_JSON));
      enterpriseUserSchema = new Schema(JsonHelper.loadJsonDocument(ClassPathReferences.ENTERPRISE_USER_SCHEMA_JSON));

      resourceComparator = new ResourceComparator(userSchema, Arrays.asList(enterpriseUserSchema),
                                                  // the excluded attributes are set in the different test-methods
                                                  Collections.emptyList(),
                                                  ResourceComparator.AttributeHandlingType.EXCLUDE);
    }

    /**
     * Uses {@code EXCLUDE} with an empty attribute selection.<br/>
     * Both inputs use the same {@link FileReferences#USER_RESOURCE_WITH_EXTENSION} fixture. The JSON shows an
     * excerpt.<br/>
     * Expected equality is {@code true}.
     *
     * <pre>{@code
     * Left                                               Right
     * {                                                  {
     *   "id": "2819c223-7f76-453a-919d-413861904646",      "id": "2819c223-7f76-453a-919d-413861904646",
     *   "userName": "chuck",                               "userName": "chuck",
     *   "nickName": "chucky"                               "nickName": "chucky"
     * }                                                  }
     * }</pre>
     */
    @DisplayName("success: resources are identical")
    @Test
    public void testIdenticalResources()
    {
      User user1 = JsonHelper.loadJsonDocument(USER_RESOURCE_WITH_EXTENSION, User.class);
      User user2 = JsonHelper.loadJsonDocument(USER_RESOURCE_WITH_EXTENSION, User.class);

      Assertions.assertTrue(resourceComparator.equals(user1, user2));
    }

    /**
     * Uses {@code EXCLUDE} with an empty attribute selection.<br/>
     * Expected equality is {@code true}.
     *
     * <pre>{@code
     * Left    Right
     * null    null
     * }</pre>
     */
    @DisplayName("success: null-resources are equal")
    @Test
    public void testNullValues()
    {
      Assertions.assertTrue(resourceComparator.equals(null, null));
    }

    /**
     * Uses {@code EXCLUDE} with an empty attribute selection.<br/>
     * Expected equality is {@code false}.
     *
     * <pre>{@code
     * Left                        Right
     * {                           null
     *   "userName": "goldfish"
     * }
     * }</pre>
     */
    @DisplayName("failure: one resources is null")
    @Test
    public void testOneResourceNull()
    {
      Assertions.assertFalse(resourceComparator.equals(User.builder().userName("goldfish").build(), null));
      Assertions.assertFalse(resourceComparator.equals(null, User.builder().userName("goldfish").build()));
    }

    /**
     * Uses {@code EXCLUDE} with an empty attribute selection.<br/>
     * Expected equality is {@code false}.
     *
     * <pre>{@code
     * Left                        Right
     * {                           {
     *   "userName": "goldfish"      "userName": "goldfish",
     * }                             "nickName": "goldfish"
     *                             }
     * }</pre>
     */
    @DisplayName("failure: different attribute count")
    @Test
    public void testDifferentAttributesCount()
    {
      Assertions.assertFalse(resourceComparator.equals(User.builder().userName("goldfish").build(),
                                                       User.builder()
                                                           .userName("goldfish")
                                                           .nickName("goldfish")
                                                           .build()));
    }

    /**
     * Uses {@code EXCLUDE} with an empty attribute selection.<br/>
     * Expected equality is {@code false}.
     *
     * <pre>{@code
     * Left                         Right
     * {                            {
     *   "userName": "goldfish",      "userName": "goldfish",
     *   "nickName": "hello"          "nickName": "world"
     * }                            }
     * }</pre>
     */
    @DisplayName("failure: nickName is different")
    @Test
    public void testSimpleAttributeComparison()
    {
      User user1 = User.builder().userName("goldfish").nickName("hello").build();
      User user2 = User.builder().userName("goldfish").nickName("world").build();

      Assertions.assertFalse(resourceComparator.equals(user1, user2));
    }
  }

  @DisplayName("Compare with excluded attributes")
  @Nested
  class ExcludedAttributeTests
  {

    private Schema userSchema;

    private Schema enterpriseUserSchema;

    private ResourceComparator resourceComparator;

    @BeforeEach
    public void initializeComparator()
    {
      userSchema = new Schema(JsonHelper.loadJsonDocument(ClassPathReferences.USER_SCHEMA_JSON));
      enterpriseUserSchema = new Schema(JsonHelper.loadJsonDocument(ClassPathReferences.ENTERPRISE_USER_SCHEMA_JSON));

      resourceComparator = new ResourceComparator(userSchema, Arrays.asList(enterpriseUserSchema),
                                                  // the excluded attributes are set in the different test-methods
                                                  Collections.emptyList(),
                                                  ResourceComparator.AttributeHandlingType.EXCLUDE);
    }

    @DisplayName("attribute 'nickName' excluded from comparison")
    @Nested
    class NickNameExcludedTests
    {

      @BeforeEach
      public void initializeComparator()
      {
        resourceComparator.addAttributes(userSchema.getSchemaAttribute(RFC7643.NICK_NAME));
      }

      /**
       * Uses {@code EXCLUDE} for {@code nickName}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left                         Right
       * {                            {
       *   "userName": "goldfish",      "userName": "goldfish",
       *   "nickName": "hello"          "nickName": "world"
       * }                            }
       * }</pre>
       */
      @DisplayName("Compare 'nickName' excluded")
      @Test
      public void testSimpleAttributeComparison()
      {

        User user1 = User.builder().userName("goldfish").nickName("hello").build();
        User user2 = User.builder().userName("goldfish").nickName("world").build();

        Assertions.assertTrue(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code EXCLUDE} for {@code nickName}.<br/>
       * Both inputs use the same {@link FileReferences#USER_RESOURCE_WITH_EXTENSION} fixture. The JSON shows an
       * excerpt.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left                                               Right
       * {                                                  {
       *   "id": "2819c223-7f76-453a-919d-413861904646",      "id": "2819c223-7f76-453a-919d-413861904646",
       *   "userName": "chuck",                               "userName": "chuck",
       *   "nickName": "chucky"                               "nickName": "chucky"
       * }                                                  }
       * }</pre>
       */
      @DisplayName("success: resources are identical")
      @Test
      public void testIdenticalResources()
      {
        User user1 = JsonHelper.loadJsonDocument(USER_RESOURCE_WITH_EXTENSION, User.class);
        User user2 = JsonHelper.loadJsonDocument(USER_RESOURCE_WITH_EXTENSION, User.class);

        Assertions.assertTrue(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code EXCLUDE} for {@code nickName}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left    Right
       * null    null
       * }</pre>
       */
      @DisplayName("success: null-resources are equal")
      @Test
      public void testNullValues()
      {
        Assertions.assertTrue(resourceComparator.equals(null, null));
      }

      /**
       * Uses {@code EXCLUDE} for {@code nickName}.<br/>
       * Expected equality is {@code false}.
       *
       * <pre>{@code
       * Left                        Right
       * {                           null
       *   "userName": "goldfish"
       * }
       * }</pre>
       */
      @DisplayName("failure: one resources is null")
      @Test
      public void testOneResourceNull()
      {
        Assertions.assertFalse(resourceComparator.equals(User.builder().userName("goldfish").build(), null));
        Assertions.assertFalse(resourceComparator.equals(null, User.builder().userName("goldfish").build()));
      }

      /**
       * Uses {@code EXCLUDE} for {@code nickName}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left                        Right
       * {                           {
       *   "userName": "goldfish"      "userName": "goldfish",
       * }                             "nickName": "goldfish"
       *                             }
       * }</pre>
       */
      @DisplayName("success: different attribute count")
      @Test
      public void testDifferentAttributesCount()
      {
        Assertions.assertTrue(resourceComparator.equals(User.builder().userName("goldfish").build(),
                                                        User.builder()
                                                            .userName("goldfish")
                                                            .nickName("goldfish")
                                                            .build()));
      }

      /**
       * Uses {@code EXCLUDE} for {@code nickName}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left                         Right
       * {                            {
       *   "userName": "goldfish",      "userName": "goldfish"
       *   "nickName": "goldfish"     }
       * }
       * }</pre>
       */
      @DisplayName("success: different attribute count (part 2)")
      @Test
      public void testDifferentAttributesCount2()
      {
        Assertions.assertTrue(resourceComparator.equals(User.builder()
                                                            .userName("goldfish")
                                                            .nickName("goldfish")
                                                            .build(),
                                                        User.builder().userName("goldfish").build()));
      }
      /* ****************************************************************************************** */
    }

    @DisplayName("attribute 'name' excluded from comparison")
    @Nested
    class NameExcludedTests
    {

      @BeforeEach
      public void initializeComparator()
      {
        resourceComparator.addAttributes(userSchema.getSchemaAttribute(RFC7643.NAME));
      }

      /**
       * Uses {@code EXCLUDE} for {@code name}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left                                         Right
       * {                                            {
       *   "userName": "chuck",                         "userName": "chuck",
       *   "name": {                                    "name": {
       *     "formatted": "Sir Carlos Ray Norris",        "formatted": "Sir Carlos Ray Norris-2",
       *     "familyName": "Norris",                      "familyName": "Norris-2",
       *     "givenName": "Carlos",                       "givenName": "Carlos-2",
       *     "middleName": "Ray",                         "middleName": "Ray-2",
       *     "honorificPrefix": "Mr.",                    "honorificPrefix": "Mr.-2",
       *     "honorificSuffix": "-"                       "honorificSuffix": "-2"
       *   }                                            }
       * }                                            }
       * }</pre>
       */
      @DisplayName("Compare 'name' excluded")
      @Test
      public void testSimpleAttributeComparison()
      {

        User user1 = User.builder()
                         .userName("chuck")
                         .name(Name.builder()
                                   .formatted("Sir Carlos Ray Norris")
                                   .honorificPrefix("Mr.")
                                   .honorificSuffix("-")
                                   .givenName("Carlos")
                                   .middlename("Ray")
                                   .familyName("Norris")
                                   .build())
                         .build();
        User user2 = User.builder()
                         .userName("chuck")
                         .name(Name.builder()
                                   .formatted("Sir Carlos Ray Norris-2")
                                   .honorificPrefix("Mr.-2")
                                   .honorificSuffix("-2")
                                   .givenName("Carlos-2")
                                   .middlename("Ray-2")
                                   .familyName("Norris-2")
                                   .build())
                         .build();

        Assertions.assertTrue(resourceComparator.equals(user1, user2));
      }


      /* ****************************************************************************************** */
    }

    @DisplayName("sub-attributes of 'name' excluded from comparison")
    @Nested
    class NameSubAttributesExcludedTests
    {

      @BeforeEach
      public void initializeComparator()
      {
        SchemaAttribute nameAttribute = userSchema.getSchemaAttribute(RFC7643.NAME);
        resourceComparator.addAttributes(nameAttribute.getSubAttribute(RFC7643.GIVEN_NAME),
                                         nameAttribute.getSubAttribute(RFC7643.FAMILY_NAME));
      }

      /**
       * Uses {@code EXCLUDE} for {@code name.givenName}, {@code name.familyName}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left                                         Right
       * {                                            {
       *   "userName": "chuck",                         "userName": "chuck",
       *   "name": {                                    "name": {
       *     "formatted": "Sir Carlos Ray Norris",        "formatted": "Sir Carlos Ray Norris",
       *     "familyName": "Norris",                      "familyName": "Norris-2",
       *     "givenName": "Carlos",                       "givenName": "Carlos-2",
       *     "middleName": "Ray",                         "middleName": "Ray",
       *     "honorificPrefix": "Mr.",                    "honorificPrefix": "Mr.",
       *     "honorificSuffix": "-"                       "honorificSuffix": "-"
       *   }                                            }
       * }                                            }
       * }</pre>
       */
      @DisplayName("success: Compare 'name.givenName' and 'name.familyName' excluded")
      @Test
      public void testSimpleAttributeComparison()
      {

        User user1 = User.builder()
                         .userName("chuck")
                         .name(Name.builder()
                                   .formatted("Sir Carlos Ray Norris")
                                   .honorificPrefix("Mr.")
                                   .honorificSuffix("-")
                                   .givenName("Carlos")
                                   .middlename("Ray")
                                   .familyName("Norris")
                                   .build())
                         .build();
        User user2 = User.builder()
                         .userName("chuck")
                         .name(Name.builder()
                                   .formatted("Sir Carlos Ray Norris")
                                   .honorificPrefix("Mr.")
                                   .honorificSuffix("-")
                                   .givenName("Carlos-2")
                                   .middlename("Ray")
                                   .familyName("Norris-2")
                                   .build())
                         .build();

        Assertions.assertTrue(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code EXCLUDE} for {@code name.givenName}, {@code name.familyName}.<br/>
       * Expected equality is {@code false}.
       *
       * <pre>{@code
       * Left                                         Right
       * {                                            {
       *   "userName": "chuck",                         "userName": "chuck",
       *   "name": {                                    "name": {
       *     "formatted": "Sir Carlos Ray Norris",        "formatted": "Another name",
       *     "familyName": "Norris",                      "familyName": "Norris-2",
       *     "givenName": "Carlos",                       "givenName": "Carlos-2",
       *     "middleName": "Ray",                         "middleName": "Ray",
       *     "honorificPrefix": "Mr.",                    "honorificPrefix": "Mr.",
       *     "honorificSuffix": "-"                       "honorificSuffix": "-"
       *   }                                            }
       * }                                            }
       * }</pre>
       */
      @DisplayName("failure: Other than 'name.givenName' and 'name.familyName' are different")
      @Test
      public void testFailIfOtherAttributesAreUnequal()
      {

        User user1 = User.builder()
                         .userName("chuck")
                         .name(Name.builder()
                                   .formatted("Sir Carlos Ray Norris")
                                   .honorificPrefix("Mr.")
                                   .honorificSuffix("-")
                                   .givenName("Carlos")
                                   .middlename("Ray")
                                   .familyName("Norris")
                                   .build())
                         .build();
        User user2 = User.builder()
                         .userName("chuck")
                         .name(Name.builder()
                                   .formatted("Another name")
                                   .honorificPrefix("Mr.")
                                   .honorificSuffix("-")
                                   .givenName("Carlos-2")
                                   .middlename("Ray")
                                   .familyName("Norris-2")
                                   .build())
                         .build();

        Assertions.assertFalse(resourceComparator.equals(user1, user2));
      }
      /* ****************************************************************************************** */
    }

    @DisplayName("attribute 'emails' excluded from comparison")
    @Nested
    class EmailsAttributesExcludedTests
    {

      @BeforeEach
      public void initializeComparator()
      {
        SchemaAttribute emailsAttribute = userSchema.getSchemaAttribute(RFC7643.EMAILS);
        resourceComparator.addAttributes(emailsAttribute);
      }

      /**
       * Uses {@code EXCLUDE} for {@code emails}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left                                Right
       * {                                   {
       *   "userName": "chuck",                "userName": "chuck",
       *   "emails": [                         "emails": [
       *     {                                   {
       *       "type": "work",                     "type": "work",
       *       "value": "chuck@norris.de"          "value": "chuck@norris.de"
       *     }                                   }
       *   ]                                   ]
       * }                                   }
       * }</pre>
       */
      @DisplayName("success: Compare resources are equals")
      @Test
      public void testCompareSingleEmail()
      {

        User user1 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder().value("chuck@norris.de").type("work").build()))
                         .build();
        User user2 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder().value("chuck@norris.de").type("work").build()))
                         .build();

        Assertions.assertTrue(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code EXCLUDE} for {@code emails}, {@code externalId}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left                                Right
       * {                                   {
       *   "userName": "chuck",                "externalId": "123456",
       *   "emails": [                         "userName": "chuck",
       *     {                                 "emails": [
       *       "type": "work",                   {
       *       "value": "chuck@norris.de"          "type": "work",
       *     }                                     "value": "chuck@norris.de"
       *   ]                                     }
       * }                                     ]
       *                                     }
       * }</pre>
       */
      @DisplayName("success: Compare 'emails' (single emails) - also exclude externalId")
      @Test
      public void testCompareEmailsAlsoExcludeExternalId()
      {
        resourceComparator.addAttributes(userSchema.getSchemaAttribute(RFC7643.EXTERNAL_ID));

        User user1 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder().value("chuck@norris.de").type("work").build()))
                         .build();
        User user2 = User.builder()
                         .userName("chuck")
                         .externalId("123456")
                         .emails(Arrays.asList(Email.builder().value("chuck@norris.de").type("work").build()))
                         .build();

        Assertions.assertTrue(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code EXCLUDE} for {@code emails}, {@code externalId}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left                                Right
       * {                                   {
       *   "externalId": "123456",             "userName": "chuck",
       *   "userName": "chuck",                "emails": [
       *   "emails": [                           {
       *     {                                     "type": "work",
       *       "type": "work",                     "value": "chuck@norris.de"
       *       "value": "chuck@norris.de"        }
       *     }                                 ]
       *   ]                                 }
       * }
       * }</pre>
       */
      @DisplayName("success: Compare 'emails' (single emails) - also exclude externalId - part 2")
      @Test
      public void testCompareEmailsAlsoExcludeExternalId2()
      {
        resourceComparator.addAttributes(userSchema.getSchemaAttribute(RFC7643.EXTERNAL_ID));

        User user1 = User.builder()
                         .userName("chuck")
                         .externalId("123456")
                         .emails(Arrays.asList(Email.builder().value("chuck@norris.de").type("work").build()))
                         .build();
        User user2 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder().value("chuck@norris.de").type("work").build()))
                         .build();

        Assertions.assertTrue(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code EXCLUDE} for {@code emails}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left                                Right
       * {                                   {
       *   "userName": "chuck",                "userName": "chuck",
       *   "emails": [                         "emails": [
       *     {                                   {
       *       "type": "work",                     "type": "home",
       *       "value": "chuck@norris.de"          "value": "chuck@norris.de"
       *     }                                   }
       *   ]                                   ]
       * }                                   }
       * }</pre>
       */
      @DisplayName("success: Compare emails have differences")
      @Test
      public void testEmailHasDifferences()
      {

        User user1 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder().value("chuck@norris.de").type("work").build()))
                         .build();
        User user2 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder().value("chuck@norris.de").type("home").build()))
                         .build();

        Assertions.assertTrue(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code EXCLUDE} for {@code emails}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left                                Right
       * {                                   {
       *   "userName": "chuck",                "userName": "chuck",
       *   "emails": [                         "emails": [
       *     {                                   {
       *       "type": "work",                     "type": "work",
       *       "value": "chuck@norris.de"          "value": "chuck@norris.de"
       *     }                                   },
       *   ]                                     {
       * }                                         "type": "home",
       *                                           "value": "chucky@norris.de"
       *                                         }
       *                                       ]
       *                                     }
       * }</pre>
       */
      @DisplayName("success: Compare emails have different lengths")
      @Test
      public void testEmailHaveDifferentLengths()
      {

        User user1 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder().value("chuck@norris.de").type("work").build()))
                         .build();
        User user2 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder().value("chuck@norris.de").type("work").build(),
                                               Email.builder().value("chucky@norris.de").type("home").build()))
                         .build();

        Assertions.assertTrue(resourceComparator.equals(user1, user2));
      }

      /* ****************************************************************************************** */
    }

    @DisplayName("sub-attributes of 'emails' excluded from comparison")
    @Nested
    class SubAttributesOfEmailsExcludedTests
    {

      @BeforeEach
      public void initializeComparator()
      {
        SchemaAttribute emailsAttribute = userSchema.getSchemaAttribute(RFC7643.EMAILS);
        resourceComparator.addAttributes(emailsAttribute.getSubAttribute(RFC7643.PRIMARY),
                                         emailsAttribute.getSubAttribute(RFC7643.DISPLAY));
      }

      /**
       * Uses {@code EXCLUDE} for {@code emails.primary}, {@code emails.display}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left                                Right
       * {                                   {
       *   "userName": "chuck",                "userName": "chuck",
       *   "emails": [                         "emails": [
       *     {                                   {
       *       "type": "work",                     "type": "work",
       *       "primary": true,                    "primary": true,
       *       "display": "test-value",            "display": "test-value",
       *       "value": "chuck@norris.de"          "value": "chuck@norris.de"
       *     }                                   }
       *   ]                                   ]
       * }                                   }
       * }</pre>
       */
      @DisplayName("success: Compared resources are equals")
      @Test
      public void testSimpleAttributeComparison()
      {

        User user1 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder()
                                                    .value("chuck@norris.de")
                                                    .display("test-value")
                                                    .primary(true)
                                                    .type("work")
                                                    .build()))
                         .build();
        User user2 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder()
                                                    .value("chuck@norris.de")
                                                    .display("test-value")
                                                    .primary(true)
                                                    .type("work")
                                                    .build()))
                         .build();

        Assertions.assertTrue(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code EXCLUDE} for {@code emails.primary}, {@code emails.display}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left                                 Right
       * {                                    {
       *   "userName": "chuck",                 "userName": "chuck",
       *   "emails": [                          "emails": [
       *     {                                    {
       *       "type": "home",                      "type": "work",
       *       "value": "chucky@norris.de"          "primary": true,
       *     },                                     "display": "test-value",
       *     {                                      "value": "chuck@norris.de"
       *       "type": "work",                    },
       *       "primary": true,                   {
       *       "display": "test-value",             "type": "home",
       *       "value": "chuck@norris.de"           "value": "chucky@norris.de"
       *     }                                    }
       *   ]                                    ]
       * }                                    }
       * }</pre>
       */
      @DisplayName("success: Compared resources are equals (different order)")
      @Test
      public void testEmailsDifferentOrder()
      {

        User user1 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder().value("chucky@norris.de").type("home").build(),
                                               Email.builder()
                                                    .value("chuck@norris.de")
                                                    .display("test-value")
                                                    .primary(true)
                                                    .type("work")
                                                    .build()))
                         .build();
        User user2 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder()
                                                    .value("chuck@norris.de")
                                                    .display("test-value")
                                                    .primary(true)
                                                    .type("work")
                                                    .build(),
                                               Email.builder().value("chucky@norris.de").type("home").build()))
                         .build();

        Assertions.assertTrue(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code EXCLUDE} for {@code emails.primary}, {@code emails.display}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left                                 Right
       * {                                    {
       *   "userName": "chuck",                 "userName": "chuck",
       *   "emails": [                          "emails": [
       *     {                                    {
       *       "type": "home",                      "type": "work",
       *       "value": "chucky@norris.de"          "primary": false,
       *     },                                     "display": "test-value",
       *     {                                      "value": "chuck@norris.de"
       *       "type": "work",                    },
       *       "primary": true,                   {
       *       "display": "test-value",             "type": "home",
       *       "value": "chuck@norris.de"           "value": "chucky@norris.de"
       *     }                                    }
       *   ]                                    ]
       * }                                    }
       * }</pre>
       */
      @DisplayName("success: Compared resources are equals (different order) (primary ignored)")
      @Test
      public void testEmailsDifferentOrderPrimaryIgnored()
      {

        User user1 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder().value("chucky@norris.de").type("home").build(),
                                               Email.builder()
                                                    .value("chuck@norris.de")
                                                    .display("test-value")
                                                    .primary(true)
                                                    .type("work")
                                                    .build()))
                         .build();
        User user2 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder()
                                                    .value("chuck@norris.de")
                                                    .display("test-value")
                                                    .primary(false)
                                                    .type("work")
                                                    .build(),
                                               Email.builder().value("chucky@norris.de").type("home").build()))
                         .build();

        Assertions.assertTrue(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code EXCLUDE} for {@code emails.primary}, {@code emails.display}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left                                 Right
       * {                                    {
       *   "userName": "chuck",                 "userName": "chuck",
       *   "emails": [                          "emails": [
       *     {                                    {
       *       "type": "home",                      "type": "work",
       *       "value": "chucky@norris.de"          "primary": true,
       *     },                                     "display": "other-display",
       *     {                                      "value": "chuck@norris.de"
       *       "type": "work",                    },
       *       "primary": true,                   {
       *       "display": "test-value",             "type": "home",
       *       "value": "chuck@norris.de"           "value": "chucky@norris.de"
       *     }                                    }
       *   ]                                    ]
       * }                                    }
       * }</pre>
       */
      @DisplayName("success: Compared resources are equals (different order) (display ignored)")
      @Test
      public void testEmailsDifferentOrderDisplayIgnored()
      {

        User user1 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder().value("chucky@norris.de").type("home").build(),
                                               Email.builder()
                                                    .value("chuck@norris.de")
                                                    .display("test-value")
                                                    .primary(true)
                                                    .type("work")
                                                    .build()))
                         .build();
        User user2 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder()
                                                    .value("chuck@norris.de")
                                                    .display("other-display")
                                                    .primary(true)
                                                    .type("work")
                                                    .build(),
                                               Email.builder().value("chucky@norris.de").type("home").build()))
                         .build();

        Assertions.assertTrue(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code EXCLUDE} for {@code emails.primary}, {@code emails.display}.<br/>
       * Expected equality is {@code false}.
       *
       * <pre>{@code
       * Left                                 Right
       * {                                    {
       *   "userName": "chuck",                 "userName": "chuck",
       *   "emails": [                          "emails": [
       *     {                                    {
       *       "type": "home",                      "type": "work",
       *       "value": "chucky@norris.de"          "primary": true,
       *     },                                     "display": "test-value",
       *     {                                      "value": "chucky-2@norris.de"
       *       "type": "work",                    },
       *       "primary": true,                   {
       *       "display": "test-value",             "type": "home",
       *       "value": "chuck@norris.de"           "value": "chucky@norris.de"
       *     }                                    }
       *   ]                                    ]
       * }                                    }
       * }</pre>
       */
      @DisplayName("success: Compared resources are equals (different order, different values)")
      @Test
      public void testEmailsDifferentOrderDifferentValues()
      {

        User user1 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder().value("chucky@norris.de").type("home").build(),
                                               Email.builder()
                                                    .value("chuck@norris.de")
                                                    .display("test-value")
                                                    .primary(true)
                                                    .type("work")
                                                    .build()))
                         .build();
        User user2 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder()
                                                    .value("chucky-2@norris.de")
                                                    .display("test-value")
                                                    .primary(true)
                                                    .type("work")
                                                    .build(),
                                               Email.builder().value("chucky@norris.de").type("home").build()))
                         .build();

        Assertions.assertFalse(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code EXCLUDE} for {@code emails.primary}, {@code emails.display}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left                                Right
       * {                                   {
       *   "userName": "chuck",                "userName": "chuck",
       *   "emails": [                         "emails": [
       *     {                                   {
       *       "type": "work",                     "type": "work",
       *       "primary": true,                    "primary": false,
       *       "display": "test-value",            "display": "test-value-2",
       *       "value": "chuck@norris.de"          "value": "chuck@norris.de"
       *     }                                   }
       *   ]                                   ]
       * }                                   }
       * }</pre>
       */
      @DisplayName("failure: Compare emails have differences")
      @Test
      public void testEmailHasDifferences()
      {

        User user1 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder()
                                                    .value("chuck@norris.de")
                                                    .display("test-value")
                                                    .primary(true)
                                                    .type("work")
                                                    .build()))
                         .build();
        User user2 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder()
                                                    .value("chuck@norris.de")
                                                    .display("test-value-2")
                                                    .primary(false)
                                                    .type("work")
                                                    .build()))
                         .build();

        Assertions.assertTrue(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code EXCLUDE} for {@code emails.primary}, {@code emails.display}.<br/>
       * Expected equality is {@code false}.
       *
       * <pre>{@code
       * Left                                Right
       * {                                   {
       *   "userName": "chuck",                "userName": "chuck",
       *   "emails": [                         "emails": [
       *     {                                   {
       *       "type": "work",                     "type": "work",
       *       "value": "chuck@norris.de"          "value": "chuck@norris.de"
       *     }                                   },
       *   ]                                     {
       * }                                         "type": "home",
       *                                           "value": "chucky@norris.de"
       *                                         }
       *                                       ]
       *                                     }
       * }</pre>
       */
      @DisplayName("failure: Compare emails have different lengths")
      @Test
      public void testEmailHaveDifferentLengths()
      {

        User user1 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder().value("chuck@norris.de").type("work").build()))
                         .build();
        User user2 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder().value("chuck@norris.de").type("work").build(),
                                               Email.builder().value("chucky@norris.de").type("home").build()))
                         .build();

        Assertions.assertFalse(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code EXCLUDE} for {@code emails.primary}, {@code emails.display}.<br/>
       * Expected equality is {@code false}.
       *
       * <pre>{@code
       * Left                                Right
       * {                                   {
       *   "userName": "chuck",                "userName": "chuck",
       *   "emails": [                         "emails": [
       *     {                                   {
       *       "type": "work",                     "type": "home",
       *       "value": "chuck@norris.de"          "value": "chuck@norris.de"
       *     }                                   }
       *   ]                                   ]
       * }                                   }
       * }</pre>
       */
      @DisplayName("failure: Compare emails have different types")
      @Test
      public void testEmailHaveDifferentTypes()
      {

        User user1 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder().value("chuck@norris.de").type("work").build()))
                         .build();
        User user2 = User.builder()
                         .userName("chuck")
                         .emails(Arrays.asList(Email.builder().value("chuck@norris.de").type("home").build()))
                         .build();

        Assertions.assertFalse(resourceComparator.equals(user1, user2));
      }

      /* ****************************************************************************************** */
    }

    /* ****************************************************************************************** */
  }

  @DisplayName("Compare with specific attributes")
  @Nested
  class IncludedAttributeTests
  {

    private Schema userSchema;

    private Schema enterpriseUserSchema;

    private ResourceComparator resourceComparator;

    @BeforeEach
    public void initializeComparator()
    {
      userSchema = new Schema(JsonHelper.loadJsonDocument(ClassPathReferences.USER_SCHEMA_JSON));
      enterpriseUserSchema = new Schema(JsonHelper.loadJsonDocument(ClassPathReferences.ENTERPRISE_USER_SCHEMA_JSON));

      resourceComparator = new ResourceComparator(userSchema, Arrays.asList(enterpriseUserSchema),
                                                  // the excluded attributes are set in the different test-methods
                                                  Collections.emptyList(),
                                                  ResourceComparator.AttributeHandlingType.INCLUDE);
    }

    @DisplayName("Compare by nickName only")
    @Nested
    public class CompareByNicknameOnlyTest
    {

      @BeforeEach
      public void initializeComparator()
      {
        resourceComparator.addAttributes(userSchema.getSchemaAttribute(RFC7643.NICK_NAME));
      }

      /**
       * Uses {@code INCLUDE} for {@code nickName}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left                      Right
       * {                         {
       *   "userName": "chuck",      "userName": "chucky",
       *   "nickName": "hello"       "nickName": "hello"
       * }                         }
       * }</pre>
       */
      @DisplayName("success: Compare 'nickName' only")
      @Test
      public void testCompareNicknameOnly()
      {

        User user1 = User.builder().userName("chuck").nickName("hello").build();
        User user2 = User.builder().userName("chucky").nickName("hello").build();

        Assertions.assertTrue(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code INCLUDE} for {@code nickName}.<br/>
       * Expected equality is {@code false}.
       *
       * <pre>{@code
       * Left                      Right
       * {                         {
       *   "userName": "chuck",      "userName": "chucky",
       *   "nickName": "hello"       "nickName": "world"
       * }                         }
       * }</pre>
       */
      @DisplayName("failure: Compare 'nickName' only")
      @Test
      public void testCompareNicknameOnlyFailure()
      {

        User user1 = User.builder().userName("chuck").nickName("hello").build();
        User user2 = User.builder().userName("chucky").nickName("world").build();

        Assertions.assertFalse(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code INCLUDE} for {@code nickName}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left                     Right
       * {                        {
       *   "userName": "chuck"      "userName": "chuck",
       * }                          "nickName": null
       *                          }
       * }</pre>
       */
      @DisplayName("An omitted nickName compares equal to an explicit null")
      @Test
      public void comparesUnassignedNicknames()
      {
        User absent = User.builder().userName("chuck").build();
        User explicitNull = User.builder().userName("chuck").build();
        explicitNull.putNull(RFC7643.NICK_NAME);

        assertComparison(resourceComparator, absent, explicitNull, true, "unassigned nickName");
      }
      /* ******************************************************************************************** */
    }

    @DisplayName("Compare by givenName and familyName only")
    @Nested
    class CompareBySubAttributeGivenNameAndFamilyNameOnly
    {

      @BeforeEach
      public void initializeComparator()
      {
        SchemaAttribute nameAttribute = userSchema.getSchemaAttribute(RFC7643.NAME);
        resourceComparator.addAttributes(nameAttribute.getSubAttribute(RFC7643.GIVEN_NAME),
                                         nameAttribute.getSubAttribute(RFC7643.FAMILY_NAME));
      }

      /**
       * Uses {@code INCLUDE} for {@code name.givenName}, {@code name.familyName}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left                        Right
       * {                           {
       *   "userName": "chuck",        "userName": "chucky",
       *   "name": {                   "name": {
       *     "givenName": "Chuck"        "givenName": "Chuck"
       *   }                           }
       * }                           }
       * }</pre>
       */
      @DisplayName("success: Compare 'givenName' only")
      @Test
      public void testCompareGivenName()
      {

        User user1 = User.builder().userName("chuck").name(Name.builder().givenName("Chuck").build()).build();
        User user2 = User.builder().userName("chucky").name(Name.builder().givenName("Chuck").build()).build();

        Assertions.assertTrue(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code INCLUDE} for {@code name.givenName}, {@code name.familyName}.<br/>
       * Expected equality is {@code false}.
       *
       * <pre>{@code
       * Left                        Right
       * {                           {
       *   "userName": "chuck",        "userName": "chucky",
       *   "name": {                   "name": {
       *     "givenName": "Chuck"        "givenName": "Chucky"
       *   }                           }
       * }                           }
       * }</pre>
       */
      @DisplayName("failure: Compare 'givenName' only")
      @Test
      public void testCompareGivenNameFailure()
      {

        User user1 = User.builder().userName("chuck").name(Name.builder().givenName("Chuck").build()).build();
        User user2 = User.builder().userName("chucky").name(Name.builder().givenName("Chucky").build()).build();

        Assertions.assertFalse(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code INCLUDE} for {@code name.givenName}, {@code name.familyName}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left                           Right
       * {                              {
       *   "userName": "chuck",           "userName": "chucky",
       *   "name": {                      "name": {
       *     "familyName": "Norris",        "familyName": "Norris",
       *     "givenName": "Chuck"           "givenName": "Chuck"
       *   }                              }
       * }                              }
       * }</pre>
       */
      @DisplayName("success: Compare 'givenName' and 'familyName'")
      @Test
      public void testCompareGivenNameAndFamilyName()
      {

        User user1 = User.builder()
                         .userName("chuck")
                         .name(Name.builder().givenName("Chuck").familyName("Norris").build())
                         .build();
        User user2 = User.builder()
                         .userName("chucky")
                         .name(Name.builder().givenName("Chuck").familyName("Norris").build())
                         .build();

        Assertions.assertTrue(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code INCLUDE} for {@code name.givenName}, {@code name.familyName}.<br/>
       * Expected equality is {@code false}.
       *
       * <pre>{@code
       * Left                           Right
       * {                              {
       *   "userName": "chuck",           "userName": "chucky",
       *   "name": {                      "name": {
       *     "familyName": "Norris",        "familyName": "Norris-2",
       *     "givenName": "Chuck"           "givenName": "Chuck"
       *   }                              }
       * }                              }
       * }</pre>
       */
      @DisplayName("failure: Compare 'givenName' and 'familyName'")
      @Test
      public void testCompareGivenNameAndFamilyNameFailure()
      {

        User user1 = User.builder()
                         .userName("chuck")
                         .name(Name.builder().givenName("Chuck").familyName("Norris").build())
                         .build();
        User user2 = User.builder()
                         .userName("chucky")
                         .name(Name.builder().givenName("Chuck").familyName("Norris-2").build())
                         .build();

        Assertions.assertFalse(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code INCLUDE} for {@code name.givenName}, {@code name.familyName}.<br/>
       * Expected equality is {@code false}.
       *
       * <pre>{@code
       * Left                           Right
       * {                              {
       *   "userName": "chuck",           "userName": "chucky",
       *   "name": {                      "name": {
       *     "familyName": "Norris",        "familyName": "Norris",
       *     "givenName": "Chuck"           "givenName": "Chuck-2"
       *   }                              }
       * }                              }
       * }</pre>
       */
      @DisplayName("failure: Compare 'givenName' and 'familyName' part-2")
      @Test
      public void testCompareGivenNameAndFamilyNameFailure2()
      {

        User user1 = User.builder()
                         .userName("chuck")
                         .name(Name.builder().givenName("Chuck").familyName("Norris").build())
                         .build();
        User user2 = User.builder()
                         .userName("chucky")
                         .name(Name.builder().givenName("Chuck-2").familyName("Norris").build())
                         .build();

        Assertions.assertFalse(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code INCLUDE} for {@code name.givenName}, {@code name.familyName}.<br/>
       * Expected equality is {@code false}.
       *
       * <pre>{@code
       * Left                           Right
       * {                              {
       *   "userName": "chuck",           "userName": "chucky",
       *   "name": {                      "name": {
       *     "familyName": "Norris",        "familyName": "Norris-2",
       *     "givenName": "Chuck"           "givenName": "Chuck-2"
       *   }                              }
       * }                              }
       * }</pre>
       */
      @DisplayName("failure: Compare 'givenName' and 'familyName' part-3")
      @Test
      public void testCompareGivenNameAndFamilyNameFailure3()
      {

        User user1 = User.builder()
                         .userName("chuck")
                         .name(Name.builder().givenName("Chuck").familyName("Norris").build())
                         .build();
        User user2 = User.builder()
                         .userName("chucky")
                         .name(Name.builder().givenName("Chuck-2").familyName("Norris-2").build())
                         .build();

        Assertions.assertFalse(resourceComparator.equals(user1, user2));
      }
      /* ******************************************************************************************** */
    }

    @DisplayName("Compare by EnterpriseUser costCenter only")
    @Nested
    class CompareByEnterpriseUserCostCenter
    {

      @BeforeEach
      public void initializeComparator()
      {
        SchemaAttribute costCenterAttribute = enterpriseUserSchema.getSchemaAttribute(RFC7643.COST_CENTER);
        resourceComparator.addAttributes(costCenterAttribute);
      }

      /**
       * Uses {@code INCLUDE} for {@code User:costCenter}.<br/>
       * Expected equality is {@code true}.
       *
       * <pre>{@code
       * Left
       * {
       *   "userName": "chuck",
       *   "urn:ietf:params:scim:schemas:extension:enterprise:2.0:User": {
       *     "costCenter": "hello"
       *   }
       * }
       *
       * Right
       * {
       *   "userName": "chucky",
       *   "urn:ietf:params:scim:schemas:extension:enterprise:2.0:User": {
       *     "costCenter": "hello"
       *   }
       * }
       * }</pre>
       */
      @DisplayName("success: compare costCenter")
      @Test
      public void testCompareCostCenter()
      {
        EnterpriseUser enterpriseUser1 = EnterpriseUser.builder().costCenter("hello").build();
        User user1 = User.builder().userName("chuck").enterpriseUser(enterpriseUser1).build();

        EnterpriseUser enterpriseUser2 = EnterpriseUser.builder().costCenter("hello").build();
        User user2 = User.builder().userName("chucky").enterpriseUser(enterpriseUser2).build();

        Assertions.assertTrue(resourceComparator.equals(user1, user2));
      }

      /**
       * Uses {@code INCLUDE} for {@code User:costCenter}.<br/>
       * Expected equality is {@code false}.
       *
       * <pre>{@code
       * Left
       * {
       *   "userName": "chuck",
       *   "urn:ietf:params:scim:schemas:extension:enterprise:2.0:User": {
       *     "costCenter": "hello"
       *   }
       * }
       *
       * Right
       * {
       *   "userName": "chucky",
       *   "urn:ietf:params:scim:schemas:extension:enterprise:2.0:User": {
       *     "costCenter": "world"
       *   }
       * }
       * }</pre>
       */
      @DisplayName("failure: compare costCenter")
      @Test
      public void testCompareCostCenterDifferentValues()
      {
        EnterpriseUser enterpriseUser1 = EnterpriseUser.builder().costCenter("hello").build();
        User user1 = User.builder().userName("chuck").enterpriseUser(enterpriseUser1).build();

        EnterpriseUser enterpriseUser2 = EnterpriseUser.builder().costCenter("world").build();
        User user2 = User.builder().userName("chucky").enterpriseUser(enterpriseUser2).build();

        Assertions.assertFalse(resourceComparator.equals(user1, user2));
      }

      /* ******************************************************************************************** */
    }

    @DisplayName("Compare by emails attribute")
    @Nested
    class CompareByEmailsAttribute
    {

      @BeforeEach
      public void initializeComparator()
      {
        SchemaAttribute emailsAttribute = userSchema.getSchemaAttribute(RFC7643.EMAILS);
        resourceComparator.addAttributes(emailsAttribute);
      }

      @DisplayName("Single emails Tests")
      @Nested
      class SingleEmailTest
      {

        /**
         * Uses {@code INCLUDE} for {@code emails}.<br/>
         * Expected equality is {@code true}.
         *
         * <pre>{@code
         * Left                                     Right
         * {                                        {
         *   "userName": "chuck",                     "userName": "chucky",
         *   "emails": [                              "emails": [
         *     {                                        {
         *       "type": "home",                          "type": "home",
         *       "primary": true,                         "primary": true,
         *       "display": "chucky@norris.com",          "display": "chucky@norris.com",
         *       "value": "chuck@norris.com"              "value": "chuck@norris.com"
         *     }                                        }
         *   ]                                        ]
         * }                                        }
         * }</pre>
         */
        @DisplayName("success: Compare 'emails' (single email)")
        @Test
        public void testCompareEmails()
        {

          User user1 = User.builder()
                           .userName("chuck")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(true)
                                                      .build()))
                           .build();
          User user2 = User.builder()
                           .userName("chucky")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(true)
                                                      .build()))
                           .build();

          Assertions.assertTrue(resourceComparator.equals(user1, user2));
        }

        /**
         * Uses {@code INCLUDE} for {@code emails}.<br/>
         * Expected equality is {@code false}.
         *
         * <pre>{@code
         * Left                                     Right
         * {                                        {
         *   "userName": "chuck",                     "userName": "chucky",
         *   "emails": [                              "emails": [
         *     {                                        {
         *       "type": "home",                          "type": "home",
         *       "primary": true,                         "primary": true,
         *       "display": "chucky@norris.com",          "display": "chucky@norris.com",
         *       "value": "chuck@norris.com"              "value": "chuck@norris-2.com"
         *     }                                        }
         *   ]                                        ]
         * }                                        }
         * }</pre>
         */
        @DisplayName("failure: Compare 'emails' (single email)")
        @Test
        public void testCompareSingleEmailFailure()
        {

          User user1 = User.builder()
                           .userName("chuck")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(true)
                                                      .build()))
                           .build();
          User user2 = User.builder()
                           .userName("chucky")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris-2.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(true)
                                                      .build()))
                           .build();

          Assertions.assertFalse(resourceComparator.equals(user1, user2));
        }

        /**
         * Uses {@code INCLUDE} for {@code emails}.<br/>
         * Expected equality is {@code false}.
         *
         * <pre>{@code
         * Left                                     Right
         * {                                        {
         *   "userName": "chuck",                     "userName": "chucky",
         *   "emails": [                              "emails": [
         *     {                                        {
         *       "type": "home",                          "type": "home",
         *       "primary": true,                         "primary": true,
         *       "display": "chucky@norris.com",          "display": "chucky@norris-2.com",
         *       "value": "chuck@norris.com"              "value": "chuck@norris.com"
         *     }                                        }
         *   ]                                        ]
         * }                                        }
         * }</pre>
         */
        @DisplayName("failure: Compare 'emails' (single email) part-2")
        @Test
        public void testCompareSingleEmailFailure2()
        {

          User user1 = User.builder()
                           .userName("chuck")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(true)
                                                      .build()))
                           .build();
          User user2 = User.builder()
                           .userName("chucky")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris-2.com")
                                                      .type("home")
                                                      .primary(true)
                                                      .build()))
                           .build();

          Assertions.assertFalse(resourceComparator.equals(user1, user2));
        }

        /**
         * Uses {@code INCLUDE} for {@code emails}.<br/>
         * Expected equality is {@code false}.
         *
         * <pre>{@code
         * Left                                     Right
         * {                                        {
         *   "userName": "chuck",                     "userName": "chucky",
         *   "emails": [                              "emails": [
         *     {                                        {
         *       "type": "home",                          "type": "home-2",
         *       "primary": true,                         "primary": true,
         *       "display": "chucky@norris.com",          "display": "chucky@norris.com",
         *       "value": "chuck@norris.com"              "value": "chuck@norris.com"
         *     }                                        }
         *   ]                                        ]
         * }                                        }
         * }</pre>
         */
        @DisplayName("failure: Compare 'emails' (single email) part-3")
        @Test
        public void testCompareSingleEmailFailure3()
        {

          User user1 = User.builder()
                           .userName("chuck")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(true)
                                                      .build()))
                           .build();
          User user2 = User.builder()
                           .userName("chucky")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home-2")
                                                      .primary(true)
                                                      .build()))
                           .build();

          Assertions.assertFalse(resourceComparator.equals(user1, user2));
        }

        /**
         * Uses {@code INCLUDE} for {@code emails}.<br/>
         * Expected equality is {@code false}.
         *
         * <pre>{@code
         * Left                                     Right
         * {                                        {
         *   "userName": "chuck",                     "userName": "chucky",
         *   "emails": [                              "emails": [
         *     {                                        {
         *       "type": "home",                          "type": "home",
         *       "primary": true,                         "primary": false,
         *       "display": "chucky@norris.com",          "display": "chucky@norris.com",
         *       "value": "chuck@norris.com"              "value": "chuck@norris.com"
         *     }                                        }
         *   ]                                        ]
         * }                                        }
         * }</pre>
         */
        @DisplayName("failure: Compare 'emails' (single email) part-4")
        @Test
        public void testCompareSingleEmailFailure4()
        {

          User user1 = User.builder()
                           .userName("chuck")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(true)
                                                      .build()))
                           .build();
          User user2 = User.builder()
                           .userName("chucky")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(false)
                                                      .build()))
                           .build();

          Assertions.assertFalse(resourceComparator.equals(user1, user2));
        }

        /**
         * Uses {@code INCLUDE} for {@code emails}.<br/>
         * Expected equality is {@code false}.
         *
         * <pre>{@code
         * Left                                     Right
         * {                                        {
         *   "userName": "chuck",                     "userName": "chucky",
         *   "emails": [                              "emails": [
         *     {                                        {
         *       "type": "home",                          "type": "home",
         *       "primary": true,                         "display": "chucky@norris.com",
         *       "display": "chucky@norris.com",          "value": "chuck@norris.com"
         *       "value": "chuck@norris.com"            }
         *     }                                      ]
         *   ]                                      }
         * }
         * }</pre>
         */
        @DisplayName("failure: Compare 'emails' (single email) part-5")
        @Test
        public void testCompareSingleEmailFailure5()
        {

          User user1 = User.builder()
                           .userName("chuck")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(true)
                                                      .build()))
                           .build();
          User user2 = User.builder()
                           .userName("chucky")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .build()))
                           .build();

          Assertions.assertFalse(resourceComparator.equals(user1, user2));
        }
        /* ******************************************************************************************** */
      }
      /* ******************************************************************************************** */

      @DisplayName("Multiple emails Tests")
      @Nested
      class MultipleEmailsTests
      {

        /**
         * Uses {@code INCLUDE} for {@code emails}.<br/>
         * Expected equality is {@code true}.
         *
         * <pre>{@code
         * Left                                     Right
         * {                                        {
         *   "userName": "chuck",                     "userName": "chucky",
         *   "emails": [                              "emails": [
         *     {                                        {
         *       "type": "home",                          "type": "home",
         *       "primary": true,                         "primary": true,
         *       "display": "chucky@norris.com",          "display": "chucky@norris.com",
         *       "value": "chuck@norris.com"              "value": "chuck@norris.com"
         *     },                                       },
         *     {                                        {
         *       "type": "work",                          "type": "work",
         *       "primary": false,                        "primary": false,
         *       "display": "super@mario.com",            "display": "super@mario.com",
         *       "value": "mario@nintendo.com"            "value": "mario@nintendo.com"
         *     }                                        }
         *   ]                                        ]
         * }                                        }
         * }</pre>
         */
        @DisplayName("success: Compare two 'emails'")
        @Test
        public void testCompareTwoEmails()
        {

          User user1 = User.builder()
                           .userName("chuck")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(true)
                                                      .build(),
                                                 Email.builder()
                                                      .value("mario@nintendo.com")
                                                      .display("super@mario.com")
                                                      .type("work")
                                                      .primary(false)
                                                      .build()))
                           .build();
          User user2 = User.builder()
                           .userName("chucky")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(true)
                                                      .build(),
                                                 Email.builder()
                                                      .value("mario@nintendo.com")
                                                      .display("super@mario.com")
                                                      .type("work")
                                                      .primary(false)
                                                      .build()))
                           .build();

          Assertions.assertTrue(resourceComparator.equals(user1, user2));
        }

        /**
         * Uses {@code INCLUDE} for {@code emails}.<br/>
         * Expected equality is {@code true}.
         *
         * <pre>{@code
         * Left                                     Right
         * {                                        {
         *   "userName": "chuck",                     "userName": "chucky",
         *   "emails": [                              "emails": [
         *     {                                        {
         *       "type": "work",                          "type": "home",
         *       "primary": false,                        "primary": true,
         *       "display": "super@mario.com",            "display": "chucky@norris.com",
         *       "value": "mario@nintendo.com"            "value": "chuck@norris.com"
         *     },                                       },
         *     {                                        {
         *       "type": "home",                          "type": "work",
         *       "primary": true,                         "primary": false,
         *       "display": "chucky@norris.com",          "display": "super@mario.com",
         *       "value": "chuck@norris.com"              "value": "mario@nintendo.com"
         *     }                                        }
         *   ]                                        ]
         * }                                        }
         * }</pre>
         */
        @DisplayName("success: Compare two 'emails' (different orders)")
        @Test
        public void testCompareTwoEmailsDifferentOrders()
        {

          User user1 = User.builder()
                           .userName("chuck")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("mario@nintendo.com")
                                                      .display("super@mario.com")
                                                      .type("work")
                                                      .primary(false)
                                                      .build(),
                                                 Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(true)
                                                      .build()))
                           .build();
          User user2 = User.builder()
                           .userName("chucky")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(true)
                                                      .build(),
                                                 Email.builder()
                                                      .value("mario@nintendo.com")
                                                      .display("super@mario.com")
                                                      .type("work")
                                                      .primary(false)
                                                      .build()))
                           .build();

          Assertions.assertTrue(resourceComparator.equals(user1, user2));
        }

        /**
         * Uses {@code INCLUDE} for {@code emails}.<br/>
         * Expected equality is {@code false}.
         *
         * <pre>{@code
         * Left                                     Right
         * {                                        {
         *   "userName": "chuck",                     "userName": "chucky",
         *   "emails": [                              "emails": [
         *     {                                        {
         *       "type": "home",                          "type": "home",
         *       "primary": true,                         "primary": true,
         *       "display": "chucky@norris.com",          "display": "chucky@norris.com",
         *       "value": "chuck@norris.com"              "value": "chuck@norris-2.com"
         *     },                                       },
         *     {                                        {
         *       "type": "work",                          "type": "work",
         *       "primary": false,                        "primary": false,
         *       "display": "super@mario.com",            "display": "super@mario.com",
         *       "value": "mario@nintendo.com"            "value": "mario@nintendo.com"
         *     }                                        }
         *   ]                                        ]
         * }                                        }
         * }</pre>
         */
        @DisplayName("failure: Compare two 'emails'")
        @Test
        public void testCompareTwoEmailsFailure()
        {

          User user1 = User.builder()
                           .userName("chuck")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(true)
                                                      .build(),
                                                 Email.builder()
                                                      .value("mario@nintendo.com")
                                                      .display("super@mario.com")
                                                      .type("work")
                                                      .primary(false)
                                                      .build()))
                           .build();
          User user2 = User.builder()
                           .userName("chucky")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris-2.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(true)
                                                      .build(),
                                                 Email.builder()
                                                      .value("mario@nintendo.com")
                                                      .display("super@mario.com")
                                                      .type("work")
                                                      .primary(false)
                                                      .build()))
                           .build();

          Assertions.assertFalse(resourceComparator.equals(user1, user2));
        }

        /**
         * Uses {@code INCLUDE} for {@code emails}.<br/>
         * Expected equality is {@code false}.
         *
         * <pre>{@code
         * Left                                     Right
         * {                                        {
         *   "userName": "chuck",                     "userName": "chucky",
         *   "emails": [                              "emails": [
         *     {                                        {
         *       "type": "home",                          "type": "home",
         *       "primary": true,                         "primary": true,
         *       "display": "chucky@norris.com",          "display": "chucky@norris-2.com",
         *       "value": "chuck@norris.com"              "value": "chuck@norris.com"
         *     },                                       },
         *     {                                        {
         *       "type": "work",                          "type": "work",
         *       "primary": false,                        "primary": false,
         *       "display": "super@mario.com",            "display": "super@mario.com",
         *       "value": "mario@nintendo.com"            "value": "mario@nintendo.com"
         *     }                                        }
         *   ]                                        ]
         * }                                        }
         * }</pre>
         */
        @DisplayName("failure: Compare two 'emails' part-2")
        @Test
        public void testCompareTwoEmailsFailure2()
        {

          User user1 = User.builder()
                           .userName("chuck")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(true)
                                                      .build(),
                                                 Email.builder()
                                                      .value("mario@nintendo.com")
                                                      .display("super@mario.com")
                                                      .type("work")
                                                      .primary(false)
                                                      .build()))
                           .build();
          User user2 = User.builder()
                           .userName("chucky")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris-2.com")
                                                      .type("home")
                                                      .primary(true)
                                                      .build(),
                                                 Email.builder()
                                                      .value("mario@nintendo.com")
                                                      .display("super@mario.com")
                                                      .type("work")
                                                      .primary(false)
                                                      .build()))
                           .build();

          Assertions.assertFalse(resourceComparator.equals(user1, user2));
        }

        /**
         * Uses {@code INCLUDE} for {@code emails}.<br/>
         * Expected equality is {@code false}.
         *
         * <pre>{@code
         * Left                                     Right
         * {                                        {
         *   "userName": "chuck",                     "userName": "chucky",
         *   "emails": [                              "emails": [
         *     {                                        {
         *       "type": "home",                          "type": "home-2",
         *       "primary": true,                         "primary": true,
         *       "display": "chucky@norris.com",          "display": "chucky@norris.com",
         *       "value": "chuck@norris.com"              "value": "chuck@norris.com"
         *     },                                       },
         *     {                                        {
         *       "type": "work",                          "type": "work",
         *       "primary": false,                        "primary": false,
         *       "display": "super@mario.com",            "display": "super@mario.com",
         *       "value": "mario@nintendo.com"            "value": "mario@nintendo.com"
         *     }                                        }
         *   ]                                        ]
         * }                                        }
         * }</pre>
         */
        @DisplayName("failure: Compare two 'emails' part-3")
        @Test
        public void testCompareTwoEmailsFailure3()
        {

          User user1 = User.builder()
                           .userName("chuck")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(true)
                                                      .build(),
                                                 Email.builder()
                                                      .value("mario@nintendo.com")
                                                      .display("super@mario.com")
                                                      .type("work")
                                                      .primary(false)
                                                      .build()))
                           .build();
          User user2 = User.builder()
                           .userName("chucky")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home-2")
                                                      .primary(true)
                                                      .build(),
                                                 Email.builder()
                                                      .value("mario@nintendo.com")
                                                      .display("super@mario.com")
                                                      .type("work")
                                                      .primary(false)
                                                      .build()))
                           .build();

          Assertions.assertFalse(resourceComparator.equals(user1, user2));
        }

        /**
         * Uses {@code INCLUDE} for {@code emails}.<br/>
         * Expected equality is {@code false}.
         *
         * <pre>{@code
         * Left                                     Right
         * {                                        {
         *   "userName": "chuck",                     "userName": "chucky",
         *   "emails": [                              "emails": [
         *     {                                        {
         *       "type": "home",                          "type": "home",
         *       "primary": true,                         "primary": false,
         *       "display": "chucky@norris.com",          "display": "chucky@norris.com",
         *       "value": "chuck@norris.com"              "value": "chuck@norris.com"
         *     },                                       },
         *     {                                        {
         *       "type": "work",                          "type": "work",
         *       "primary": false,                        "primary": false,
         *       "display": "super@mario.com",            "display": "super@mario.com",
         *       "value": "mario@nintendo.com"            "value": "mario@nintendo.com"
         *     }                                        }
         *   ]                                        ]
         * }                                        }
         * }</pre>
         */
        @DisplayName("failure: Compare two 'emails' part-4")
        @Test
        public void testCompareTwoEmailsFailure4()
        {

          User user1 = User.builder()
                           .userName("chuck")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(true)
                                                      .build(),
                                                 Email.builder()
                                                      .value("mario@nintendo.com")
                                                      .display("super@mario.com")
                                                      .type("work")
                                                      .primary(false)
                                                      .build()))
                           .build();
          User user2 = User.builder()
                           .userName("chucky")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(false)
                                                      .build(),
                                                 Email.builder()
                                                      .value("mario@nintendo.com")
                                                      .display("super@mario.com")
                                                      .type("work")
                                                      .primary(false)
                                                      .build()))
                           .build();

          Assertions.assertFalse(resourceComparator.equals(user1, user2));
        }

        /**
         * Uses {@code INCLUDE} for {@code emails}.<br/>
         * Expected equality is {@code false}.
         *
         * <pre>{@code
         * Left                                     Right
         * {                                        {
         *   "userName": "chuck",                     "userName": "chucky",
         *   "emails": [                              "emails": [
         *     {                                        {
         *       "type": "work",                          "type": "home",
         *       "primary": false,                        "primary": false,
         *       "display": "super@mario.com",            "display": "chucky@norris.com",
         *       "value": "mario@nintendo.com"            "value": "chuck@norris.com"
         *     },                                       },
         *     {                                        {
         *       "type": "home",                          "type": "work",
         *       "primary": true,                         "primary": false,
         *       "display": "chucky@norris.com",          "display": "super@mario.com",
         *       "value": "chuck@norris.com"              "value": "mario@nintendo.com"
         *     }                                        }
         *   ]                                        ]
         * }                                        }
         * }</pre>
         */
        @DisplayName("failure: Compare two 'emails' part-4 -> different order")
        @Test
        public void testCompareTwoEmailsFailure4DifferentOrder()
        {

          User user1 = User.builder()
                           .userName("chuck")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("mario@nintendo.com")
                                                      .display("super@mario.com")
                                                      .type("work")
                                                      .primary(false)
                                                      .build(),
                                                 Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(true)
                                                      .build()))
                           .build();
          User user2 = User.builder()
                           .userName("chucky")
                           .emails(Arrays.asList(Email.builder()
                                                      .value("chuck@norris.com")
                                                      .display("chucky@norris.com")
                                                      .type("home")
                                                      .primary(false)
                                                      .build(),
                                                 Email.builder()
                                                      .value("mario@nintendo.com")
                                                      .display("super@mario.com")
                                                      .type("work")
                                                      .primary(false)
                                                      .build()))
                           .build();

          Assertions.assertFalse(resourceComparator.equals(user1, user2));
        }

        /* ******************************************************************************************** */
      }

      /* ******************************************************************************************** */
    }
    /* ******************************************************************************************** */
  }
}
