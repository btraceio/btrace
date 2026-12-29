# BTrace Docker Images

Official container images for [BTrace](https://github.com/btraceio/btrace) - a safe, dynamic tracing tool for the Java platform.

Images are published to the GitHub Container Registry as `ghcr.io/btraceio/btrace` by the release workflow; pull them with `docker pull ghcr.io/btraceio/btrace:3.1.0-RC2` (no login needed for the public package).

## Quick Start

```dockerfile
# Copy BTrace into your application image
FROM ghcr.io/btraceio/btrace:3.1.0-RC2 AS btrace
FROM bellsoft/liberica-openjdk-debian:21-cds

COPY --from=btrace /opt/btrace /opt/btrace
ENV BTRACE_HOME=/opt/btrace PATH="${PATH}:/opt/btrace/bin"

# Your application...
```

## Tags

Every release publishes three version tags and moves the three floating ones
(`.github/workflows/release.yml`, job `publish-container-images`); a release candidate publishes
only its three version tags (`<version>`, `<version>-alpine`, `<version>-distroless`) and leaves
the floating ones on the last release:

| Variant | Pinned tag | Floating tag |
|---------|------------|--------------|
| Debian | `3.0.0` | `latest` |
| Alpine | `3.0.0-alpine` | `latest-alpine` |
| Distroless | `3.0.0-distroless` | `latest-distroless` |

Use a pinned tag for anything that is built or deployed more than once. The agent is injected into
your application's JVM, so a floating tag makes the build non-reproducible and picks up the next
major release unasked (4.0 removes support for Java < 17). For a byte-for-byte reproducible build,
add the digest that `docker buildx imagetools inspect ghcr.io/btraceio/btrace:3.1.0-RC2` prints:
`FROM ghcr.io/btraceio/btrace:3.1.0-RC2@sha256:<digest>`. The `latest` tags are a convenience for local
experiments.

## Image Variants

### Debian: `ghcr.io/btraceio/btrace:<version>`
**Debian-based** - Full distribution with all tools and shell access

- **Base:** BellSoft Liberica OpenJDK 21 JDK on Debian
- **Use case:** General purpose, development, interactive debugging
- **Includes:** Complete BTrace toolchain, shell access, samples
- **Best for:** Development environments, interactive troubleshooting

```dockerfile
FROM ghcr.io/btraceio/btrace:3.1.0-RC2
```

### Alpine: `ghcr.io/btraceio/btrace:<version>-alpine`
**Alpine-based** - Smaller footprint for cloud environments

- **Base:** Alpine Linux with OpenJDK 21
- **Use case:** Kubernetes sidecars, resource-constrained environments
- **Includes:** Complete BTrace toolchain, smaller base OS
- **Best for:** Production sidecars, cloud deployments

```dockerfile
FROM ghcr.io/btraceio/btrace:3.1.0-RC2-alpine
```

### Distroless: `ghcr.io/btraceio/btrace:<version>-distroless`
**Distroless** - Minimal attack surface for security-focused deployments

- **Base:** Google Distroless Java 21
- **Use case:** Production agent mode, minimal security surface
- **Includes:** BTrace runtime JARs only (no shell, no scripts)
- **Best for:** Production applications using `-javaagent`

```dockerfile
FROM ghcr.io/btraceio/btrace:3.1.0-RC2-distroless AS btrace
FROM gcr.io/distroless/java21-debian12
COPY --from=btrace /opt/btrace/libs /opt/btrace/libs
```

## Usage Patterns

### Pattern 1: Multi-Stage Build

Most common - copy BTrace into your application image:

```dockerfile
FROM ghcr.io/btraceio/btrace:3.1.0-RC2 AS btrace
FROM bellsoft/liberica-openjdk-debian:21-cds
WORKDIR /app

COPY target/myapp.jar /app/
COPY --from=btrace /opt/btrace /opt/btrace

ENV BTRACE_HOME=/opt/btrace
ENV PATH="${PATH}:${BTRACE_HOME}/bin"

ENTRYPOINT ["java", "-jar", "myapp.jar"]
```

**Usage:**
```bash
docker build -t myapp:latest .
docker run -d --name myapp myapp:latest
docker exec myapp btrace <PID> /scripts/Trace.java
```

### Pattern 2: Kubernetes Sidecar

Run the BTrace client as a sidecar container. The application image must **also** contain BTrace
at the same path, `/opt/btrace` — build it with Pattern 1. The client asks the target JVM to load
`/opt/btrace/libs/btrace.jar` through the Attach API, and the target JVM resolves that path in its
own container filesystem, not the sidecar's. Against an application image without `/opt/btrace` the
attach fails (`Agent JAR not found or no Agent-Class attribute` in the client, `Error opening zip
file or JAR manifest missing: /opt/btrace/libs/btrace.jar` in the application's log).

```yaml
apiVersion: v1
kind: Pod
metadata:
  name: myapp-with-btrace
spec:
  shareProcessNamespace: true  # Required!
  containers:
  - name: myapp
    image: myapp:latest  # built with Pattern 1, so it contains /opt/btrace

  - name: btrace-sidecar
    image: ghcr.io/btraceio/btrace:3.1.0-RC2-alpine
    command: ["/bin/sh", "-c", "while true; do sleep 30; done"]
    volumeMounts:
    - name: btrace-scripts
      mountPath: /scripts

  volumes:
  - name: btrace-scripts
    configMap:
      name: btrace-scripts
```

**Usage:**
```bash
kubectl exec myapp-with-btrace -c btrace-sidecar -- \
  sh -c 'btrace $(pgrep -f "[m]yapp.jar") /scripts/Trace.java'
```

`pgrep -f` matches full command lines, so the pattern must match only the application JVM: the
`[m]` bracket keeps it from matching the `sh -c` wrapper, whose own command line contains the
pattern. Adjust it to something unique to your application's `java` command line.

### Pattern 3: Development Image

Extend BTrace image for development:

```dockerfile
FROM ghcr.io/btraceio/btrace:3.1.0-RC2-alpine

COPY target/myapp.jar /app/myapp.jar
COPY scripts/*.class /scripts/

ENTRYPOINT ["btracer"]
CMD ["-v", "-o", "/tmp/btrace-output.txt", "/scripts/Trace.class", "-jar", "/app/myapp.jar"]
```

`btracer` takes `<options> <compiled script> <java args>`: the script must be precompiled with
`btracec` (the agent does not compile sources), and everything after it is passed to `java`.

### Pattern 4: Distroless Production

Minimal image with BTrace agent:

```dockerfile
FROM ghcr.io/btraceio/btrace:3.1.0-RC2-distroless AS btrace
FROM gcr.io/distroless/java21-debian12
WORKDIR /app

COPY --from=build /app/target/myapp.jar /app/
COPY --from=btrace /opt/btrace/libs /opt/btrace/libs

ENTRYPOINT ["java", \
  "-javaagent:/opt/btrace/libs/btrace.jar=script=/scripts/Trace.class", \
  "-jar", "/app/myapp.jar"]
```

The agent loads only precompiled probes (`btracec -d scripts Trace.java`); a `script=` path that is
a source file is skipped. Copy the compiled `.class` into the image yourself, e.g.
`COPY scripts/ /scripts/`.

BTrace 3.0 ships as a single self-contained, masked JAR (`btrace.jar`, task `btraceJar` in `btrace-dist/build.gradle`; it declares itself as its own `Boot-Class-Path`), so there is no separate `btrace-boot.jar` and no `-Xbootclasspath/a:` flag needed — see [Masked JAR Architecture](../docs/architecture/MaskedJarArchitecture.md).

### Pattern 5: Docker Compose

Local development with BTrace:

```yaml
version: '3.8'
services:
  myapp:
    image: myapp:latest
    ports:
      - "8080:8080"

  btrace:
    image: ghcr.io/btraceio/btrace:3.1.0-RC2-alpine
    network_mode: "service:myapp"
    pid: "service:myapp"
    volumes:
      - ./scripts:/scripts
      - ./output:/output
    command: >
      sh -c 'sleep 5; btrace $$(pgrep -f "[m]yapp.jar") /scripts/Trace.java'
```

## Image Selection Guide

| Variant | Base | Shell | Scripts | Use Case |
|---------|------|-------|---------|----------|
| **(default)** | Debian (Liberica JDK 21) | ✓ | ✓ | Development, debugging |
| **alpine** | Alpine (OpenJDK 21) | ✓ | ✓ | Kubernetes sidecar |
| **distroless** | Distroless Java 21 | ✗ | ✗ | Production agent mode |

**Recommendations:**
- **Development:** Use `btrace:3.0.0` for full tooling
- **Kubernetes Sidecar:** Use `btrace:3.0.0-alpine` for size efficiency
- **Production Agent:** Use `btrace:3.0.0-distroless` for security

## Environment Variables

| Variable | Default | Description |
|----------|---------|-------------|
| `BTRACE_HOME` | `/opt/btrace` | BTrace installation directory |
| `JAVA_HOME` | (set by the image) | Java installation path (Debian: inherited from the base image; Alpine: `/usr/lib/jvm/default-jvm`) |
| `BTRACE_VERBOSE` | `false` | Print `BTRACE_HOME`, `JAVA_HOME` and `java -version` on startup |

## Scenarios

### Troubleshoot Production Issue

```bash
# Copy script into container
docker cp Troubleshoot.java myapp:/tmp/

# Find Java process PID
docker exec myapp jps -l

# Attach BTrace (the probe output is printed here; Ctrl+C detaches)
docker exec -it myapp btrace <PID> /tmp/Troubleshoot.java
```

### Continuous Monitoring in Kubernetes

```bash
# Deploy scripts as ConfigMap
kubectl create configmap btrace-scripts \
  --from-file=Monitor.java=./scripts/Monitor.java

# Deploy application with sidecar (the Pattern 2 manifest)
kubectl apply -f app-with-btrace-sidecar.yaml

# Attach from the sidecar; the probe output is printed here
kubectl exec -it myapp-with-btrace -c btrace-sidecar -- \
  sh -c 'btrace $(pgrep -f "[m]yapp.jar") /scripts/Monitor.java'

# Update the script without restarting the pod (the mounted ConfigMap refreshes after a
# short delay; detach and run btrace again to deploy the new version)
kubectl create configmap btrace-scripts \
  --from-file=Monitor.java=./scripts/Monitor.java \
  --dry-run=client -o yaml | kubectl apply -f -
```

### Performance Profiling

```dockerfile
FROM ghcr.io/btraceio/btrace:3.1.0-RC2 AS btrace
FROM bellsoft/liberica-openjdk-debian:21-cds

COPY --from=btrace /opt/btrace /opt/btrace
ENV BTRACE_HOME=/opt/btrace PATH="${PATH}:/opt/btrace/bin"

COPY target/myapp.jar /app/
COPY scripts/Profile*.class /scripts/

ENTRYPOINT ["btracer", \
  "-v", "-o", "/tmp/profile.txt", \
  "/scripts/ProfileMethods.class", \
  "-jar", "/app/myapp.jar"]
```

## Best Practices

1. **Use specific version tags in production:**
   ```dockerfile
   FROM ghcr.io/btraceio/btrace:3.1.0-RC2  # Good
   # Avoid outside local experiments: the floating `latest`, `latest-alpine`, `latest-distroless` tags
   ```

2. **Multi-stage builds minimize size:**
   ```dockerfile
   FROM ghcr.io/btraceio/btrace:3.1.0-RC2 AS btrace
   FROM your-app-image
   COPY --from=btrace /opt/btrace /opt/btrace
   ```

3. **Enable process namespace sharing in Kubernetes:**
   ```yaml
   spec:
     shareProcessNamespace: true  # Required!
   ```

4. **Store scripts in ConfigMaps:**
   ```bash
   kubectl create configmap btrace-scripts --from-file=./scripts/
   ```

5. **Use appropriate security contexts:**
   ```yaml
   securityContext:
     runAsNonRoot: true
     readOnlyRootFilesystem: true
     capabilities:
       drop: ["ALL"]
       add: ["SYS_PTRACE"]  # Required
   ```
   The BTrace images set no `USER` (they run as root), so `runAsNonRoot: true` also needs a
   `runAsUser`.

6. **Monitor BTrace overhead:**
   - Start with minimal instrumentation
   - Test in staging first
   - Use sampling for high-frequency events

## Troubleshooting

### "Cannot attach to process" / "BTrace server not available at port 2020"
```bash
# Plain Docker: share the target's PID namespace (to attach) and its network
# namespace (the client then connects to the agent on localhost:2020).
# The target image must contain BTrace at /opt/btrace (see Pattern 2).
docker run --rm --pid=container:target-container --network=container:target-container \
  -v "$PWD/scripts":/scripts ghcr.io/btraceio/btrace:3.1.0-RC2 btrace <PID> /scripts/Trace.java

# Kubernetes: verify shareProcessNamespace
kubectl get pod myapp -o yaml | grep shareProcessNamespace
```

### "BTRACE_HOME not found"
```bash
# Verify installation
docker exec myapp sh -c 'ls -la $BTRACE_HOME'
docker exec myapp env | grep BTRACE
```

### "Java tools not available"
```bash
# Ensure JDK (not JRE) is installed
docker exec myapp java -version
docker exec myapp which javac

# Java 9+: the launchers in /opt/btrace/bin already pass
# --add-exports jdk.internal.jvmstat/sun.jvmstat.monitor=ALL-UNNAMED; nothing to set
```

## Building Images Locally

```bash
# Build BTrace distribution first
./gradlew :btrace-dist:build

# Build Docker images (skipped unless -PdockerEnabled is given); tags them
# ghcr.io/btraceio/btrace:<project version>[-alpine|-distroless] and latest[-alpine|-distroless]
./gradlew -PdockerEnabled :btrace-dist:buildDockerImages

# Or build manually: the Dockerfiles expect a context with the distribution under btrace/
# plus docker-entrypoint.sh, which buildDockerContext assembles
./gradlew :btrace-dist:buildDockerContext
cd docker
docker build -t ghcr.io/btraceio/btrace:local -f Dockerfile ../btrace-dist/build/docker-context
docker build -t ghcr.io/btraceio/btrace:local-alpine -f Dockerfile.alpine ../btrace-dist/build/docker-context
docker build -t ghcr.io/btraceio/btrace:local-distroless -f Dockerfile.distroless ../btrace-dist/build/docker-context
```

## Supported Platforms

- **linux/amd64** - Intel/AMD 64-bit (all variants)
- **linux/arm64** - ARM 64-bit (all variants)

## License

BTrace is licensed under the Apache License, Version 2.0. The bundled `btrace-jvmstat` and
`btrace-jmx` extensions, and the files listed in the distribution's NOTICE (among them the
`BTraceUtils` compatibility class inside `btrace.jar`), are licensed under GPLv2 with the Classpath
Exception; the image label `org.opencontainers.image.licenses` says so.

## Links

- **GitHub:** https://github.com/btraceio/btrace
- **Documentation:** https://github.com/btraceio/btrace/tree/main/docs
- **Issues:** https://github.com/btraceio/btrace/issues
- **Container images (GitHub Container Registry):** https://github.com/btraceio/btrace/pkgs/container/btrace

## Support

For questions and support:
- GitHub Issues: https://github.com/btraceio/btrace/issues
- Documentation: https://github.com/btraceio/btrace/tree/main/docs
