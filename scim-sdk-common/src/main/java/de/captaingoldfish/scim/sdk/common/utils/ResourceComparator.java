package de.captaingoldfish.scim.sdk.common.utils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.BooleanNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import de.captaingoldfish.scim.sdk.common.constants.AttributeNames.RFC7643;
import de.captaingoldfish.scim.sdk.common.constants.enums.Type;
import de.captaingoldfish.scim.sdk.common.schemas.Schema;
import de.captaingoldfish.scim.sdk.common.schemas.SchemaAttribute;
import lombok.Data;


/**
 * Compares SCIM resources using the declared schemas and the configured attribute selection. Simple arrays
 * are compared in order. Complex arrays are compared without regard to order and retain duplicate counts.
 *
 * @author Pascal Knueppel
 * @since 26.02.2024
 */
public class ResourceComparator
{

  /**
   * the main schema of the resource (the ResourceType object is not part of the common-module, so we need to
   * stick to schemas)
   */
  private final Schema mainSchema;

  /**
   * the extensions of the resource (the ResourceType object is not part of the common-module, so we need to
   * stick to schemas)
   */
  private final List<Schema> extensions;

  /**
   * the attributes to exclude or include for comparison
   */
  private final List<SchemaAttribute> attributes;

  /**
   * how to handle the attributes in {@link #attributes}
   */
  private final AttributeHandlingType attributeHandlingType;

  public ResourceComparator(Schema mainSchema,
                            List<Schema> extensions,
                            List<SchemaAttribute> attributes,
                            AttributeHandlingType attributeHandlingType)
  {
    this.mainSchema = Objects.requireNonNull(mainSchema);
    this.extensions = Optional.ofNullable(extensions).orElseGet(Collections::emptyList);
    this.attributes = Optional.ofNullable(attributes).map(ArrayList::new).orElseGet(ArrayList::new);
    this.attributeHandlingType = Optional.ofNullable(attributeHandlingType).orElse(AttributeHandlingType.EXCLUDE);
  }

  public void addAttributes(SchemaAttribute schemaAttribute, SchemaAttribute... schemaAttributes)
  {
    attributes.add(schemaAttribute);
    Optional.ofNullable(schemaAttributes).ifPresent(attributeArray -> {
      for ( SchemaAttribute attribute : attributeArray )
      {
        attributes.add(attribute);
      }
    });
  }

  /**
   * Compares the selected schema attributes. An empty selection compares all declared attributes.
   */
  public boolean equals(ObjectNode resource1, ObjectNode resource2)
  {
    if (resource1 == null || resource2 == null)
    {
      return resource1 == resource2;
    }

    Set<String> selectedPaths = attributes.stream()
                                          .filter(Objects::nonNull)
                                          .map(ResourceComparator::attributePath)
                                          .collect(Collectors.toSet());
    boolean exclude = AttributeHandlingType.EXCLUDE.equals(attributeHandlingType);
    boolean includeAll = exclude || selectedPaths.isEmpty();
    List<ComparedAttribute> mainAttributes = selectAttributes(mainSchema.getAttributes(),
                                                              selectedPaths,
                                                              includeAll,
                                                              exclude);
    if (!compareAttributes(mainAttributes, resource1, resource2))
    {
      return false;
    }

    for ( Schema extension : extensions )
    {
      List<ComparedAttribute> extensionAttributes = selectAttributes(extension.getAttributes(),
                                                                     selectedPaths,
                                                                     includeAll,
                                                                     exclude);
      JsonNode namespace1 = findAttribute(resource1, extension.getNonNullId());
      JsonNode namespace2 = findAttribute(resource2, extension.getNonNullId());
      for ( ComparedAttribute attribute : extensionAttributes )
      {
        // Accept flattened extensions only when the unqualified name has a single schema owner.
        boolean useFlat = (namespace1 == null || namespace2 == null) && isUnambiguous(extension, attribute.name);
        JsonNode value1 = findAttribute(namespace1 == null && useFlat ? resource1 : namespace1, attribute.name);
        JsonNode value2 = findAttribute(namespace2 == null && useFlat ? resource2 : namespace2, attribute.name);
        if (!attribute.matches(value1, value2))
        {
          return false;
        }
      }
    }
    return true;
  }

  private boolean isUnambiguous(Schema extension, String name)
  {
    return mainSchema.getSchemaAttribute(name) == null
           && extensions.stream().noneMatch(schema -> schema != extension && schema.getSchemaAttribute(name) != null);
  }

  private static String attributePath(SchemaAttribute attribute)
  {
    return attribute.getFullResourceName().toLowerCase(Locale.ROOT);
  }

  private static List<ComparedAttribute> selectAttributes(List<SchemaAttribute> definitions,
                                                          Set<String> selectedPaths,
                                                          boolean includeAll,
                                                          boolean exclude)
  {
    List<ComparedAttribute> result = new ArrayList<>();
    for ( SchemaAttribute attribute : definitions )
    {
      boolean selected = selectedPaths.contains(attributePath(attribute));
      if (exclude && selected)
      {
        continue;
      }

      boolean include = includeAll || selected;
      boolean complex = Type.COMPLEX.equals(attribute.getType());
      List<ComparedAttribute> children = complex
        ? selectAttributes(attribute.getSubAttributes(), selectedPaths, include, exclude) : Collections.emptyList();
      if (include || !children.isEmpty())
      {
        result.add(new ComparedAttribute(attribute.getName(), attribute.isMultiValued(), complex, children,
                                         primaryDefault(attribute)));
      }
    }
    return result;
  }

  private static JsonNode primaryDefault(SchemaAttribute attribute)
  {
    // RFC 7643, section 2.4 defines the default for the primary flag in multi-valued complex attributes.
    if (RFC7643.PRIMARY.equalsIgnoreCase(attribute.getName()) && Type.BOOLEAN.equals(attribute.getType())
        && !attribute.isMultiValued() && attribute.isChildOfMultivaluedComplexAttribute()
        && attribute.getDefaultValue() == null)
    {
      return BooleanNode.FALSE;
    }
    return null;
  }

  private static boolean compareAttributes(List<ComparedAttribute> attributes, JsonNode node1, JsonNode node2)
  {
    for ( ComparedAttribute attribute : attributes )
    {
      if (!attribute.matches(findAttribute(node1, attribute.name), findAttribute(node2, attribute.name)))
      {
        return false;
      }
    }
    return true;
  }

  private static JsonNode findAttribute(JsonNode node, String name)
  {
    if (node == null)
    {
      return null;
    }
    JsonNode value = node.get(name);
    if (value != null)
    {
      return value;
    }
    for ( Map.Entry<String, JsonNode> entry : node.properties() )
    {
      if (name.equalsIgnoreCase(entry.getKey()))
      {
        return entry.getValue();
      }
    }
    return null;
  }

  @Data
  private static final class ComparedAttribute
  {

    private final String name;

    private final boolean multiValued;

    private final boolean complex;

    private final List<ComparedAttribute> children;

    private final JsonNode unassignedValue;

    private ComparedAttribute(String name,
                              boolean multiValued,
                              boolean complex,
                              List<ComparedAttribute> children,
                              JsonNode unassignedValue)
    {
      this.name = name;
      this.multiValued = multiValued;
      this.complex = complex;
      this.children = children;
      this.unassignedValue = unassignedValue;
    }

    private boolean matches(JsonNode node1, JsonNode node2)
    {
      JsonNode value1 = normalize(node1);
      JsonNode value2 = normalize(node2);
      if (value1 == null || value2 == null)
      {
        return value1 == value2;
      }
      if (complex && multiValued)
      {
        return value1 instanceof ArrayNode array1 && value2 instanceof ArrayNode array2
               && compareComplexArray(array1, array2);
      }
      return matchesEntry(value1, value2);
    }

    private JsonNode normalize(JsonNode node)
    {
      // RFC 7643, section 2.5 defines equivalent unassigned states.
      boolean unassigned = node == null || node.isNull() || (multiValued && node.isArray() && node.isEmpty());
      return unassigned ? unassignedValue : node;
    }

    private boolean matchesEntry(JsonNode node1, JsonNode node2)
    {
      if (!complex)
      {
        return JsonHelper.isEqual(node1, node2);
      }
      return node1.isObject() && node2.isObject() && compareAttributes(children, node1, node2);
    }

    private boolean compareComplexArray(ArrayNode array1, ArrayNode array2)
    {
      if (array1.size() != array2.size())
      {
        return false;
      }
      if (children.isEmpty())
      {
        return true;
      }

      // Consume matching entries at the same positions before building the frequency map.
      int lastUnmatchedIndex = array1.size() - 1;
      while (lastUnmatchedIndex >= 0 && matchesEntry(array1.get(lastUnmatchedIndex), array2.get(lastUnmatchedIndex)))
      {
        lastUnmatchedIndex--;
      }
      if (lastUnmatchedIndex < 0)
      {
        return true;
      }

      Map<ArrayEntry, Integer> entryCounts = new HashMap<>();
      for ( int i = 0 ; i <= lastUnmatchedIndex ; i++ )
      {
        entryCounts.merge(new ArrayEntry(this, array1.get(i)), 1, Integer::sum);
      }
      for ( int i = 0 ; i <= lastUnmatchedIndex ; i++ )
      {
        if (entryCounts.merge(new ArrayEntry(this, array2.get(i)), -1, Integer::sum) < 0)
        {
          return false;
        }
      }
      return true;
    }

    private int valueHash(JsonNode node)
    {
      JsonNode value = normalize(node);
      if (value == null)
      {
        return 0;
      }
      if (complex && multiValued && value.isArray())
      {
        int hash = 0;
        for ( JsonNode entry : value )
        {
          hash += entryHash(entry);
        }
        return hash;
      }
      return entryHash(value);
    }

    private int entryHash(JsonNode node)
    {
      if (!complex || !node.isObject())
      {
        return JsonHelper.comparisonHash(node);
      }

      int hash = 1;
      for ( ComparedAttribute child : children )
      {
        hash = 31 * hash + child.valueHash(findAttribute(node, child.name));
      }
      return hash;
    }
  }

  @Data
  private static final class ArrayEntry
  {

    private final ComparedAttribute attribute;

    private final JsonNode node;

    private ArrayEntry(ComparedAttribute attribute, JsonNode node)
    {
      this.attribute = attribute;
      this.node = node;
    }

    @Override
    public boolean equals(Object other)
    {
      return other instanceof ArrayEntry entry && attribute == entry.attribute
             && attribute.matchesEntry(node, entry.node);
    }

    @Override
    public int hashCode()
    {
      return attribute.entryHash(node);
    }
  }

  public enum AttributeHandlingType
  {
    EXCLUDE, INCLUDE
  }

}
