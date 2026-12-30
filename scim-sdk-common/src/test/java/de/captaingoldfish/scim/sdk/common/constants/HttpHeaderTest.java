package de.captaingoldfish.scim.sdk.common.constants;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


public class HttpHeaderTest
{

  @Test
  public void testHeaderNames()
  {
    Assertions.assertEquals("Content-Type", HttpHeader.CONTENT_TYPE);
    Assertions.assertEquals("Location", HttpHeader.LOCATION);
    Assertions.assertEquals("ETag", HttpHeader.E_TAG);
    Assertions.assertEquals("If-Match", HttpHeader.IF_MATCH);
    Assertions.assertEquals("If-None-Match", HttpHeader.IF_NONE_MATCH);
    Assertions.assertEquals("Authorization", HttpHeader.AUTHORIZATION);
    Assertions.assertEquals("WWW-Authenticate", HttpHeader.WWW_AUTHENTICATE);

    Assertions.assertEquals("Accept", HttpHeader.ACCEPT);
    Assertions.assertEquals("Accept-Encoding", HttpHeader.ACCEPT_ENCODING);
    Assertions.assertEquals("Accept-Language", HttpHeader.ACCEPT_LANGUAGE);
    Assertions.assertEquals("Access-Control-Allow-Credentials", HttpHeader.ACCESS_CONTROL_ALLOW_CREDENTIALS);
    Assertions.assertEquals("Access-Control-Allow-Headers", HttpHeader.ACCESS_CONTROL_ALLOW_HEADERS);
    Assertions.assertEquals("Access-Control-Allow-Methods", HttpHeader.ACCESS_CONTROL_ALLOW_METHODS);
    Assertions.assertEquals("Access-Control-Allow-Origin", HttpHeader.ACCESS_CONTROL_ALLOW_ORIGIN);
    Assertions.assertEquals("Access-Control-Expose-Headers", HttpHeader.ACCESS_CONTROL_EXPOSE_HEADERS);
    Assertions.assertEquals("Access-Control-Max-Age", HttpHeader.ACCESS_CONTROL_MAX_AGE);
    Assertions.assertEquals("Access-Control-Request-Headers", HttpHeader.ACCESS_CONTROL_REQUEST_HEADERS);
    Assertions.assertEquals("Access-Control-Request-Method", HttpHeader.ACCESS_CONTROL_REQUEST_METHOD);
    Assertions.assertEquals("Age", HttpHeader.AGE);
    Assertions.assertEquals("Allow", HttpHeader.ALLOW);
    Assertions.assertEquals("Cache-Control", HttpHeader.CACHE_CONTROL);
    Assertions.assertEquals("Connection", HttpHeader.CONNECTION);
    Assertions.assertEquals("Content-Disposition", HttpHeader.CONTENT_DISPOSITION);
    Assertions.assertEquals("Content-Encoding", HttpHeader.CONTENT_ENCODING);
    Assertions.assertEquals("Content-Language", HttpHeader.CONTENT_LANGUAGE);
    Assertions.assertEquals("Content-Length", HttpHeader.CONTENT_LENGTH);
    Assertions.assertEquals("Content-Location", HttpHeader.CONTENT_LOCATION);
    Assertions.assertEquals("Content-Range", HttpHeader.CONTENT_RANGE);
    Assertions.assertEquals("Content-Security-Policy", HttpHeader.CONTENT_SECURITY_POLICY);
    Assertions.assertEquals("Content-Security-Policy-Report-Only", HttpHeader.CONTENT_SECURITY_POLICY_REPORT_ONLY);
    Assertions.assertEquals("Cookie", HttpHeader.COOKIE);
    Assertions.assertEquals("Cross-Origin-Embedder-Policy", HttpHeader.CROSS_ORIGIN_EMBEDDER_POLICY);
    Assertions.assertEquals("Cross-Origin-Opener-Policy", HttpHeader.CROSS_ORIGIN_OPENER_POLICY);
    Assertions.assertEquals("Cross-Origin-Resource-Policy", HttpHeader.CROSS_ORIGIN_RESOURCE_POLICY);
    Assertions.assertEquals("Date", HttpHeader.DATE);
    Assertions.assertEquals("Expect", HttpHeader.EXPECT);
    Assertions.assertEquals("Expires", HttpHeader.EXPIRES);
    Assertions.assertEquals("Forwarded", HttpHeader.FORWARDED);
    Assertions.assertEquals("Host", HttpHeader.HOST);
    Assertions.assertEquals("If-Modified-Since", HttpHeader.IF_MODIFIED_SINCE);
    Assertions.assertEquals("If-Unmodified-Since", HttpHeader.IF_UNMODIFIED_SINCE);
    Assertions.assertEquals("Last-Modified", HttpHeader.LAST_MODIFIED);
    Assertions.assertEquals("Link", HttpHeader.LINK);
    Assertions.assertEquals("Origin", HttpHeader.ORIGIN);
    Assertions.assertEquals("Origin-Agent-Cluster", HttpHeader.ORIGIN_AGENT_CLUSTER);
    Assertions.assertEquals("Permissions-Policy", HttpHeader.PERMISSIONS_POLICY);
    Assertions.assertEquals("Pragma", HttpHeader.PRAGMA);
    Assertions.assertEquals("Proxy-Authenticate", HttpHeader.PROXY_AUTHENTICATE);
    Assertions.assertEquals("Proxy-Authorization", HttpHeader.PROXY_AUTHORIZATION);
    Assertions.assertEquals("Range", HttpHeader.RANGE);
    Assertions.assertEquals("Referer", HttpHeader.REFERER);
    Assertions.assertEquals("Referrer-Policy", HttpHeader.REFERRER_POLICY);
    Assertions.assertEquals("Retry-After", HttpHeader.RETRY_AFTER);
    Assertions.assertEquals("Server", HttpHeader.SERVER);
    Assertions.assertEquals("Set-Cookie", HttpHeader.SET_COOKIE);
    Assertions.assertEquals("Strict-Transport-Security", HttpHeader.STRICT_TRANSPORT_SECURITY);
    Assertions.assertEquals("TE", HttpHeader.TE);
    Assertions.assertEquals("Trailer", HttpHeader.TRAILER);
    Assertions.assertEquals("Transfer-Encoding", HttpHeader.TRANSFER_ENCODING);
    Assertions.assertEquals("Upgrade", HttpHeader.UPGRADE);
    Assertions.assertEquals("User-Agent", HttpHeader.USER_AGENT);
    Assertions.assertEquals("Vary", HttpHeader.VARY);
    Assertions.assertEquals("Via", HttpHeader.VIA);
    Assertions.assertEquals("X-Content-Type-Options", HttpHeader.X_CONTENT_TYPE_OPTIONS);
    Assertions.assertEquals("X-Forwarded-For", HttpHeader.X_FORWARDED_FOR);
    Assertions.assertEquals("X-Forwarded-Host", HttpHeader.X_FORWARDED_HOST);
    Assertions.assertEquals("X-Forwarded-Port", HttpHeader.X_FORWARDED_PORT);
    Assertions.assertEquals("X-Forwarded-Proto", HttpHeader.X_FORWARDED_PROTO);
    Assertions.assertEquals("X-Frame-Options", HttpHeader.X_FRAME_OPTIONS);
    Assertions.assertEquals("X-Real-IP", HttpHeader.X_REAL_IP);
  }
}
