package de.captaingoldfish.scim.sdk.common.constants;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;


/**
 * author Pascal Knueppel <br>
 * created at: 14.10.2019 - 14:13 <br>
 * <br>
 * contains the http header that are required for the SCIM protocol
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class HttpHeader
{

  public static final String CONTENT_TYPE = "Content-Type";

  public static final String LOCATION = "Location";

  public static final String E_TAG = "ETag";

  public static final String IF_MATCH = "If-Match";

  public static final String IF_NONE_MATCH = "If-None-Match";

  public static final String AUTHORIZATION = "Authorization";

  public static final String WWW_AUTHENTICATE = "WWW-Authenticate";

  public static final String ACCEPT = "Accept";

  public static final String ACCEPT_ENCODING = "Accept-Encoding";

  public static final String ACCEPT_LANGUAGE = "Accept-Language";

  public static final String ACCESS_CONTROL_ALLOW_CREDENTIALS = "Access-Control-Allow-Credentials";

  public static final String ACCESS_CONTROL_ALLOW_HEADERS = "Access-Control-Allow-Headers";

  public static final String ACCESS_CONTROL_ALLOW_METHODS = "Access-Control-Allow-Methods";

  public static final String ACCESS_CONTROL_ALLOW_ORIGIN = "Access-Control-Allow-Origin";

  public static final String ACCESS_CONTROL_EXPOSE_HEADERS = "Access-Control-Expose-Headers";

  public static final String ACCESS_CONTROL_MAX_AGE = "Access-Control-Max-Age";

  public static final String ACCESS_CONTROL_REQUEST_HEADERS = "Access-Control-Request-Headers";

  public static final String ACCESS_CONTROL_REQUEST_METHOD = "Access-Control-Request-Method";

  public static final String AGE = "Age";

  public static final String ALLOW = "Allow";

  public static final String CACHE_CONTROL = "Cache-Control";

  public static final String CONNECTION = "Connection";

  public static final String CONTENT_DISPOSITION = "Content-Disposition";

  public static final String CONTENT_ENCODING = "Content-Encoding";

  public static final String CONTENT_LANGUAGE = "Content-Language";

  public static final String CONTENT_LENGTH = "Content-Length";

  public static final String CONTENT_LOCATION = "Content-Location";

  public static final String CONTENT_RANGE = "Content-Range";

  public static final String CONTENT_SECURITY_POLICY = "Content-Security-Policy";

  public static final String CONTENT_SECURITY_POLICY_REPORT_ONLY = "Content-Security-Policy-Report-Only";

  public static final String COOKIE = "Cookie";

  public static final String CROSS_ORIGIN_EMBEDDER_POLICY = "Cross-Origin-Embedder-Policy";

  public static final String CROSS_ORIGIN_OPENER_POLICY = "Cross-Origin-Opener-Policy";

  public static final String CROSS_ORIGIN_RESOURCE_POLICY = "Cross-Origin-Resource-Policy";

  public static final String DATE = "Date";

  public static final String EXPECT = "Expect";

  public static final String EXPIRES = "Expires";

  public static final String FORWARDED = "Forwarded";

  public static final String HOST = "Host";

  public static final String IF_MODIFIED_SINCE = "If-Modified-Since";

  public static final String IF_UNMODIFIED_SINCE = "If-Unmodified-Since";

  public static final String LAST_MODIFIED = "Last-Modified";

  public static final String LINK = "Link";

  public static final String ORIGIN = "Origin";

  public static final String ORIGIN_AGENT_CLUSTER = "Origin-Agent-Cluster";

  public static final String PERMISSIONS_POLICY = "Permissions-Policy";

  public static final String PRAGMA = "Pragma";

  public static final String PROXY_AUTHENTICATE = "Proxy-Authenticate";

  public static final String PROXY_AUTHORIZATION = "Proxy-Authorization";

  public static final String RANGE = "Range";

  public static final String REFERER = "Referer";

  public static final String REFERRER_POLICY = "Referrer-Policy";

  public static final String RETRY_AFTER = "Retry-After";

  public static final String SERVER = "Server";

  public static final String SET_COOKIE = "Set-Cookie";

  public static final String STRICT_TRANSPORT_SECURITY = "Strict-Transport-Security";

  public static final String TE = "TE";

  public static final String TRAILER = "Trailer";

  public static final String TRANSFER_ENCODING = "Transfer-Encoding";

  public static final String UPGRADE = "Upgrade";

  public static final String USER_AGENT = "User-Agent";

  public static final String VARY = "Vary";

  public static final String VIA = "Via";

  public static final String X_CONTENT_TYPE_OPTIONS = "X-Content-Type-Options";

  public static final String X_FORWARDED_FOR = "X-Forwarded-For";

  public static final String X_FORWARDED_HOST = "X-Forwarded-Host";

  public static final String X_FORWARDED_PORT = "X-Forwarded-Port";

  public static final String X_FORWARDED_PROTO = "X-Forwarded-Proto";

  public static final String X_FRAME_OPTIONS = "X-Frame-Options";

  public static final String X_REAL_IP = "X-Real-IP";
}
