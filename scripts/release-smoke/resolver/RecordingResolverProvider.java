package io.btrace.smoke;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.net.spi.InetAddressResolver;
import java.net.spi.InetAddressResolverProvider;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.stream.Stream;

/**
 * Records every host name the target JVM resolves, for the release smoke's telemetry legs.
 *
 * <p>Each lookup is appended to the file named by {@code -Dbtrace.smoke.dnsLog} before anything
 * else happens. Names other than {@code localhost} and this machine's own host name are refused
 * with {@link UnknownHostException}, so nothing a leg triggers reaches a real DNS server or the
 * network. Telemetry's endpoint is a host name, so any network operation it starts begins with a
 * lookup recorded here.
 *
 * <p>Loaded through {@code META-INF/services/java.net.spi.InetAddressResolverProvider} from the
 * target's class path (JDK 18+).
 */
public final class RecordingResolverProvider extends InetAddressResolverProvider {
  @Override
  public InetAddressResolver get(Configuration configuration) {
    InetAddressResolver builtin = configuration.builtinResolver();
    String localHost = configuration.lookupLocalHostName();
    Path log = Paths.get(System.getProperty("btrace.smoke.dnsLog"));
    return new InetAddressResolver() {
      @Override
      public Stream<InetAddress> lookupByName(String host, LookupPolicy policy)
          throws UnknownHostException {
        record(log, "name " + host);
        if ("localhost".equalsIgnoreCase(host) || host.equalsIgnoreCase(localHost)) {
          return builtin.lookupByName(host, policy);
        }
        throw new UnknownHostException("release smoke refuses external lookups: " + host);
      }

      @Override
      public String lookupByAddress(byte[] addr) throws UnknownHostException {
        record(log, "address " + InetAddress.getByAddress(addr).getHostAddress());
        return builtin.lookupByAddress(addr);
      }
    };
  }

  @Override
  public String name() {
    return "btrace-release-smoke-recorder";
  }

  private static synchronized void record(Path log, String line) {
    try {
      Files.write(
          log,
          (line + System.lineSeparator()).getBytes(StandardCharsets.UTF_8),
          StandardOpenOption.CREATE,
          StandardOpenOption.APPEND);
    } catch (IOException e) {
      // A caller may swallow this (telemetry ignores every Throwable). The smoke's control leg,
      // which must find telemetry's lookup in the log, is what fails when records are lost.
      throw new IllegalStateException("cannot record lookup of " + line + " to " + log, e);
    }
  }
}
