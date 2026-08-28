# Connecting this project to JFrog Artifactory

Two files need changes: one on your machine (never committed), one in
this repo. Nothing has been changed yet — this doc just says where and
what.

## 1. `~/.m2/settings.xml` (your machine, NOT this repo)

This file doesn't exist yet at `~/.m2/settings.xml` on this machine.
Create it with the content JFrog gave you:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<settings xsi:schemaLocation="http://maven.apache.org/SETTINGS/1.2.0 https://maven.apache.org/xsd/settings-1.2.0.xsd" xmlns="http://maven.apache.org/SETTINGS/1.2.0"
    xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance">
  <servers>
    <server>
      <username>${security.getCurrentUsername()}</username>
      <password>${security.getEscapedEncryptedPassword()!"YOUR_ACTUAL_TOKEN_HERE"}</password>
      <id>central</id>
    </server>
    <server>
      <username>${security.getCurrentUsername()}</username>
      <password>${security.getEscapedEncryptedPassword()!"YOUR_ACTUAL_TOKEN_HERE"}</password>
      <id>snapshots</id>
    </server>
  </servers>
  <profiles>
    <profile>
      <repositories>
        <repository>
          <snapshots>
            <enabled>false</enabled>
          </snapshots>
          <id>central</id>
          <name>libs-release</name>
          <url>http://test.aws365.shop:8082/artifactory/libs-release</url>
        </repository>
        <repository>
          <snapshots />
          <id>snapshots</id>
          <name>libs-snapshot</name>
          <url>http://test.aws365.shop:8082/artifactory/libs-snapshot</url>
        </repository>
      </repositories>
      <pluginRepositories>
        <pluginRepository>
          <snapshots>
            <enabled>false</enabled>
          </snapshots>
          <id>central</id>
          <name>libs-release</name>
          <url>http://test.aws365.shop:8082/artifactory/libs-release</url>
        </pluginRepository>
        <pluginRepository>
          <snapshots />
          <id>snapshots</id>
          <name>libs-snapshot</name>
          <url>http://test.aws365.shop:8082/artifactory/libs-snapshot</url>
        </pluginRepository>
      </pluginRepositories>
      <id>artifactory</id>
    </profile>
  </profiles>
  <activeProfiles>
    <activeProfile>artifactory</activeProfile>
  </activeProfiles>
</settings>
```

**Before pasting your real token in**, see the warnings below — this is
sensitive and shouldn't be reused as-is from a chat/doc.

### Required addition: unblock HTTP

`test.aws365.shop` is `http://`, not `https://`. Maven 3.8.1+ blocks
plain HTTP repositories by default, so **without this addition the build
will fail outright** — verified locally: Maven refuses to even resolve
the Spring Boot parent POM, erroring with `Blocked mirror for
repositories: [...]`.

Add a `<mirrors>` block (as a sibling of `<servers>`, inside `<settings>`):

```xml
<mirrors>
  <mirror>
    <id>unblock-central-http</id>
    <mirrorOf>central</mirrorOf>
    <url>http://test.aws365.shop:8082/artifactory/libs-release</url>
    <blocked>false</blocked>
  </mirror>
  <mirror>
    <id>unblock-snapshots-http</id>
    <mirrorOf>snapshots</mirrorOf>
    <url>http://test.aws365.shop:8082/artifactory/libs-snapshot</url>
    <blocked>false</blocked>
  </mirror>
</mirrors>
```

I confirmed this specific override works (Maven moves from an instant
"Blocked mirror" refusal to an actual network connection attempt). An
earlier test from this environment against port 80 got **Connection
refused** — but the real JFrog port turned out to be **8082**, not the
default 80, so that result doesn't tell us anything about reachability.
Confirm your actual build machine can reach `test.aws365.shop:8082`
before assuming this is fully working.

Remove this `<mirrors>` block once/if `test.aws365.shop` gets HTTPS —
until then, your JFrog username and token travel in cleartext over the
network on every build.

## 2. `pom.xml` (in this repo)

Add this as a new top-level element, alongside `<build>`, so `mvn
deploy` knows where to publish the built jar (matches the `central` /
`snapshots` server ids from `settings.xml` above, which is how Maven
attaches your credentials to each):

```xml
<distributionManagement>
    <repository>
        <id>central</id>
        <name>libs-release</name>
        <url>http://test.aws365.shop:8082/artifactory/libs-release</url>
    </repository>
    <snapshotRepository>
        <id>snapshots</id>
        <name>libs-snapshot</name>
        <url>http://test.aws365.shop:8082/artifactory/libs-snapshot</url>
    </snapshotRepository>
</distributionManagement>
```

Since this project's version (`1.0.0` in `pom.xml`) has no `-SNAPSHOT`
suffix, `mvn deploy` will publish to `libs-release`, not `libs-snapshot`.

**Note:** the ids here (`central` / `snapshots`) must exactly match the
`<server>` ids in `settings.xml` — that's how Maven attaches your
credentials to each repo on deploy. If you instead name them something
else (e.g. `jfrog-releases` / `jfrog-snapshots`), add matching `<server>`
entries with those same ids to `settings.xml`, or rename one side to
match the other. Also double check both URLs actually differ — a
`snapshotRepository` pointing at `libs-release` instead of
`libs-snapshot` will silently publish snapshots into your release repo.

## ⚠️ About the token you pasted earlier

The settings.xml you shared had a literal fallback value baked into the
password field:

```
${security.getEscapedEncryptedPassword()!"cmVmdGtuOjAxOjE4MTk0NjQ3NTk6Y2s3OVdXZGN3a1RpWUxERW4zczZXVHVBcmly"}
```

That base64 string decodes to `reftkn:01:1819464759:...` — a real-looking
JFrog reference token, not a placeholder. It's normally meant to be
substituted dynamically only when downloading the file while logged into
the Artifactory UI, but a literal value ended up in what you pasted, and
it's now in this chat's history. **Regenerate/revoke that token in
JFrog** (user icon → Edit Profile → generate a new identity token)
before relying on this setup, and grab a fresh settings.xml download
rather than reusing the one above verbatim.

## Current status

- **This repo's `pom.xml`** (as checked into git): unchanged, no
  `distributionManagement`.
- **The EC2 instance** (`/home/ubuntu/sprint-boot-sample/pom.xml`):
  already has a `distributionManagement` block added directly there,
  using ids `jfrog-releases` / `jfrog-snapshots` — different from the
  `central` / `snapshots` used in the settings.xml snippet above. See
  the note in section 2 about keeping ids consistent between the two
  files.
- **`~/.m2/settings.xml` on the EC2 instance**: already exists and is
  active (that's what's producing the `Blocked mirror` error) but
  doesn't yet have the `<mirrors>` HTTP-unblock override from section 1.
- Nothing has been published to Artifactory yet — `mvn deploy` hasn't
  succeeded there.
