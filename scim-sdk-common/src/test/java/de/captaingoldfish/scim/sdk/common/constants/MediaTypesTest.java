package de.captaingoldfish.scim.sdk.common.constants;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


public class MediaTypesTest
{

  @Test
  public void testMediaTypes()
  {
    Assertions.assertEquals("application/scim+json", MediaTypes.SCIM_CONTENT_TYPE);
    Assertions.assertEquals("application/json", MediaTypes.APPLICATION_JSON_CONTENT_TYPE);
    Assertions.assertEquals("application/xml", MediaTypes.APPLICATION_XML_CONTENT_TYPE);
    Assertions.assertEquals("application/x-www-form-urlencoded", MediaTypes.APPLICATION_FORM_URLENCODED_CONTENT_TYPE);
    Assertions.assertEquals("application/octet-stream", MediaTypes.APPLICATION_OCTET_STREAM_CONTENT_TYPE);
    Assertions.assertEquals("application/pdf", MediaTypes.APPLICATION_PDF_CONTENT_TYPE);
    Assertions.assertEquals("application/zip", MediaTypes.APPLICATION_ZIP_CONTENT_TYPE);
    Assertions.assertEquals("application/problem+json", MediaTypes.APPLICATION_PROBLEM_JSON_CONTENT_TYPE);
    Assertions.assertEquals("multipart/form-data", MediaTypes.MULTIPART_FORM_DATA_CONTENT_TYPE);
    Assertions.assertEquals("text/plain", MediaTypes.TEXT_PLAIN_CONTENT_TYPE);
    Assertions.assertEquals("text/html", MediaTypes.TEXT_HTML_CONTENT_TYPE);
    Assertions.assertEquals("text/css", MediaTypes.TEXT_CSS_CONTENT_TYPE);
    Assertions.assertEquals("text/csv", MediaTypes.TEXT_CSV_CONTENT_TYPE);
    Assertions.assertEquals("text/javascript", MediaTypes.TEXT_JAVASCRIPT_CONTENT_TYPE);
    Assertions.assertEquals("image/jpeg", MediaTypes.IMAGE_JPEG_CONTENT_TYPE);
    Assertions.assertEquals("image/png", MediaTypes.IMAGE_PNG_CONTENT_TYPE);
    Assertions.assertEquals("image/gif", MediaTypes.IMAGE_GIF_CONTENT_TYPE);
    Assertions.assertEquals("image/svg+xml", MediaTypes.IMAGE_SVG_XML_CONTENT_TYPE);
  }
}
