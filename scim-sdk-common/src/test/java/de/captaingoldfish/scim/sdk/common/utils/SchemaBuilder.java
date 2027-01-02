package de.captaingoldfish.scim.sdk.common.utils;

import java.util.List;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

import de.captaingoldfish.scim.sdk.common.constants.AttributeNames.RFC7643;
import de.captaingoldfish.scim.sdk.common.schemas.Schema;
import de.captaingoldfish.scim.sdk.common.schemas.SchemaAttribute;


public final class SchemaBuilder
{

  private final ObjectNode definition = JsonNodeFactory.instance.objectNode();

  private SchemaBuilder(String id)
  {
    definition.put(RFC7643.ID, id);
    definition.put(RFC7643.NAME, "TestSchema");
  }

  public static SchemaBuilder builder(String id)
  {
    return new SchemaBuilder(id);
  }

  public SchemaBuilder name(String name)
  {
    definition.put(RFC7643.NAME, name);
    return this;
  }

  public SchemaBuilder attributes(SchemaAttribute... attributes)
  {
    definition.putArray(RFC7643.ATTRIBUTES).addAll(List.of(attributes));
    return this;
  }

  public Schema build()
  {
    return new Schema(definition);
  }
}
