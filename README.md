# Student Manager

A small Spring Boot demo app for teaching how to deploy a real app to
EC2. It's a CRUD app for managing students (add / edit / delete / list)
with a Bootstrap-based UI. Data is stored in memory — no database, no
setup required. It resets whenever the app restarts, which is fine for a
demo; the point of this repo is the deployment mechanics, not real data
persistence.

**Stack:** Java 8+ (compiled for 1.8 bytecode, runs fine on newer JDKs
too), Spring Boot 2.7, Thymeleaf. Built with Maven (the wrapper isn't
included — students will need Maven or you can generate `mvnw` with `mvn
-N io.takari:maven:wrapper`).

## Project layout

```
src/main/java/.../entity          Student model
src/main/java/.../repository      In-memory storage (a Map, seeded with sample data)
src/main/java/.../service         Business logic
src/main/java/.../controller      MVC controllers (Thymeleaf views)
src/main/resources/templates      HTML views
deploy/student-manager.service    systemd unit for running on EC2 without Docker
Dockerfile                        Builds the app image (see section 3)
```

## 1. Run it locally

```bash
mvn spring-boot:run
```

Visit **http://localhost:8080**. That's it — no database, no config.

## 2. Deploy to EC2 without Docker

### 2.1 Launch the instance

1. EC2 console → **Launch instance**.
2. AMI: **Ubuntu Server 24.04 LTS**.
3. Instance type: `t2.micro` / `t3.micro` (free-tier eligible) is plenty for a demo.
4. Create or select a key pair — you'll need it to SSH in.
5. **Security group** — add inbound rules:
   - `SSH` (22) from your IP
   - `Custom TCP` (8080) from anywhere (`0.0.0.0/0`) — or `80` if you add Nginx later (see 2.5)
6. Launch, wait for it to reach "running", note its **public IPv4 address**.

### 2.2 Connect and install Java

```bash
ssh -i your-key.pem ubuntu@<EC2_PUBLIC_IP>
```

On the instance:

```bash
sudo apt update
sudo apt install -y openjdk-17-jdk
```

(The app was compiled for Java 8 bytecode, so any JDK 8+ runs it fine.)

### 2.3 Build and ship the jar

On your laptop:

```bash
mvn clean package -DskipTests
scp -i your-key.pem target/student-manager.jar ubuntu@<EC2_PUBLIC_IP>:~/
```

On the instance:

```bash
sudo mkdir -p /opt/student-manager
sudo mv ~/student-manager.jar /opt/student-manager/
```

If instead you built the jar directly on the instance (cloned the repo
and ran `mvn clean package` there, rather than `scp`-ing a prebuilt jar
in), just run it from `target/student-manager.jar` in the steps below
instead of `/opt/student-manager/student-manager.jar`.

Try running it directly first, to confirm it works before handing it to systemd:

```bash
java -jar /opt/student-manager/student-manager.jar
```

Visit `http://<EC2_PUBLIC_IP>:8080` in a browser — you should see the
Student Manager UI. Ctrl+C to stop once confirmed.

### 2.4 Run it as a proper service (systemd)

Manually running `java -jar` dies when your SSH session closes. Use the
included systemd unit so it survives reboots and restarts on crash:

```bash
scp -i your-key.pem deploy/student-manager.service ubuntu@<EC2_PUBLIC_IP>:~/
```

On the instance:

```bash
sudo mv ~/student-manager.service /etc/systemd/system/
sudo systemctl daemon-reload
sudo systemctl enable --now student-manager
sudo systemctl status student-manager
```

Logs:

```bash
journalctl -u student-manager -f
```

Redeploying after a change: `scp` the new jar over the old one at
`/opt/student-manager/student-manager.jar`, then `sudo systemctl restart
student-manager`.

### 2.5 (Optional) Nginx on port 80

`sudo apt install -y nginx`, proxy `:80` → `127.0.0.1:8080`, so students
hit the app without typing `:8080`, and you have a place to later add
TLS (`certbot`).

## 3. Deploy to EC2 using Docker (alternative to section 2)

### 3.1 Launch the instance

Same as section 2.1 (Ubuntu Server 24.04 LTS, security group open on 22
and 8080).

### 3.2 Install Docker

```bash
ssh -i your-key.pem ubuntu@<EC2_PUBLIC_IP>
```

On the instance:

```bash
sudo apt update
sudo apt install -y docker.io
sudo systemctl enable --now docker
sudo usermod -aG docker ubuntu
```

Log out and back in (`exit`, then `ssh` again) for the group change to
take effect, so you don't need `sudo` before every `docker` command.

### 3.3 Build and run

```bash
git clone <your-repo-url>
cd student-manager
docker build -t student-manager:latest .
docker run -d --name student-manager-app -p 8080:8080 student-manager:latest
```

The `Dockerfile` is a multi-stage build: compiles the jar with Maven in
one throwaway layer, then copies just the jar into a slim JRE image.
Visit `http://<EC2_PUBLIC_IP>:8080`.

```bash
docker logs -f student-manager-app     # app logs
docker restart student-manager-app     # restart it
```

To redeploy after a code change: `git pull`, `docker build -t
student-manager:latest .` again, then `docker stop student-manager-app
&& docker rm student-manager-app` and re-run the `docker run` command
above.

## Troubleshooting

- **Can't reach the app in a browser**: check the security group allows
  inbound 8080 (or 80) from your IP/anywhere, and that it's actually
  running (`systemctl status student-manager`, or `docker ps` for the
  Docker path).
- **Data disappeared**: expected — storage is in-memory, so a restart
  (`systemctl restart student-manager`, `docker restart
  student-manager-app`, or redeploying) clears it back to the seeded
  sample students. If you need data to survive restarts, this isn't the
  right base to build on as-is — it'd need a real datastore.
