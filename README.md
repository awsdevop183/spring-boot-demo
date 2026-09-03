# Student Manager

A small Spring Boot + MySQL app for teaching how to deploy a real app to
EC2. It's a CRUD app for managing students (add / edit / delete / list)
with a Bootstrap-based UI, backed by MySQL through Spring Data JPA.

**Stack:** Java 8+ (compiled for 1.8 bytecode, runs fine on newer JDKs too),
Spring Boot 2.7, Spring Data JPA, Thymeleaf, MySQL. Built with Maven (the
wrapper isn't included — students will need Maven or you can generate
`mvnw` with `mvn -N io.takari:maven:wrapper`).

## Project layout

```
src/main/java/.../entity          Student JPA entity
src/main/java/.../repository      Spring Data repository
src/main/java/.../service         Business logic
src/main/java/.../controller      MVC controllers (Thymeleaf views)
src/main/resources/templates      HTML views
src/main/resources/application.properties   Config (reads DB creds from env vars)
deploy/student-manager.service    systemd unit for running on EC2 without Docker
docker-compose.yml                Local MySQL for development only
Dockerfile                        Builds the app image (see section 4)
```

The app is resilient to the database not being up yet: it starts either
way, DB-backed pages show a "waiting for the database" screen instead of
an error until it connects, and it connects automatically in the
background the moment the database becomes reachable — no restart
needed. This matters most for the Docker deployment below, where the app
and database are separate containers that don't start in any guaranteed
order.

## 1. Run it locally

You need MySQL running locally. Easiest way, if you have Docker:

```bash
docker compose up -d
```

This starts MySQL on `localhost:3306` with database `student_manager`,
user `root`, password `root` — matching the defaults in
`application.properties`. No Docker? Install MySQL directly and create a
database called `student_manager`; the app will create the tables itself.

Then run the app:

```bash
mvn spring-boot:run
```

Visit **http://localhost:8080**.

## 2. Build the deployable jar

```bash
mvn clean package -DskipTests
```

This produces `target/student-manager.jar` — a self-contained jar with an
embedded Tomcat server. This is the one artifact you ship to EC2.

## 3. Deploy to EC2

### 3.1 Launch the instance

1. EC2 console → **Launch instance**.
2. AMI: **Ubuntu Server 24.04 LTS**.
3. Instance type: `t2.micro` / `t3.micro` (free-tier eligible) is plenty for a demo.
4. Create or select a key pair — you'll need it to SSH in.
5. **Security group** — add inbound rules:
   - `SSH` (22) from your IP
   - `Custom TCP` (8080) from anywhere (`0.0.0.0/0`) — or `80` if you add Nginx later (see 3.6)
6. Launch, wait for it to reach "running", note its **public IPv4 address**.

### 3.2 Connect and install Java + MySQL

```bash
ssh -i your-key.pem ubuntu@<EC2_PUBLIC_IP>
```

On the instance:

```bash
sudo apt update

# Java (the app was compiled for Java 8 bytecode, so any JDK 8+ runs it fine)
sudo apt install -y openjdk-17-jdk

# MySQL server
sudo apt install -y mysql-server
sudo systemctl enable --now mysql
```

(For a real production setup you'd point `DB_HOST` at an RDS instance
instead of running the database on the same box — see 3.7.)

### 3.3 Create the database and app user

```bash
sudo mysql -u root
```

```sql
CREATE DATABASE student_manager;
CREATE USER 'student_app'@'%' IDENTIFIED BY 'change-me';
GRANT ALL PRIVILEGES ON student_manager.* TO 'student_app'@'%';
FLUSH PRIVILEGES;
EXIT;
```

Use a real password, not `change-me` — and don't reuse it anywhere else.

The app should **always** connect as `student_app`, never `root`. Ubuntu's
`mysql-server` locks `root@localhost` to OS-level (`auth_socket`) login only
— it has no password usable over TCP, which is how the app connects. If you
ever see `Access denied for user 'root'@'localhost'` in the app's logs, the
app fell back to its built-in `root`/`root` default, which means the
`DB_USERNAME`/`DB_PASSWORD` env vars from `.env` never reached it — see the
Troubleshooting section below.

### 3.4 Ship the jar

From your laptop:

```bash
scp -i your-key.pem target/student-manager.jar ubuntu@<EC2_PUBLIC_IP>:~/
```

On the instance:

```bash
sudo mkdir -p /opt/student-manager
sudo mv ~/student-manager.jar /opt/student-manager/
```

### 3.5 Configure and do a manual test run

Create `/opt/student-manager/.env` (copy `.env.example` from this repo as
a starting point, then edit):

```bash
sudo tee /opt/student-manager/.env > /dev/null <<'EOF'
DB_HOST=localhost
DB_PORT=3306
DB_NAME=student_manager
DB_USERNAME=student_app
DB_PASSWORD=change-me
SERVER_PORT=8080
EOF
```

Try running it directly first, to confirm everything's wired up before
handing it to systemd:

```bash
set -a; source /opt/student-manager/.env; set +a
java -jar /opt/student-manager/student-manager.jar
```

If instead you built the jar directly on the instance (cloned the repo
and ran `mvn clean package` there, rather than `scp`-ing a prebuilt jar
in from your laptop), run it straight from the build output — same
`.env` sourcing, just a different jar path:

```bash
set -a; source /opt/student-manager/.env; set +a
java -jar target/student-manager.jar
```

Visit `http://<EC2_PUBLIC_IP>:8080` in a browser — you should see the
Student Manager UI. Ctrl+C to stop once confirmed.

### 3.6 Run it as a proper service (systemd)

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

### 3.7 (Optional, for a more "real" setup) Nginx on port 80 + RDS

Two natural next steps once the basics are working, good follow-up
lessons:

- **Nginx reverse proxy**: `sudo apt install -y nginx`, proxy `:80` →
  `127.0.0.1:8080`, so students hit the app without typing `:8080`, and
  you have a place to later add TLS (`certbot`).
- **Amazon RDS instead of local MySQL**: create a MySQL RDS instance,
  point `DB_HOST` in `.env` at its endpoint, open the RDS security group
  to the EC2 instance's security group on port 3306, and skip section
  3.2's MySQL install entirely. This is the more realistic
  production pattern — app server and database on separate, independently
  scalable machines.

## 4. Deploy to EC2 using Docker (alternative to sections 2-3)

This runs the app and MySQL as two separate containers on one EC2
instance, each started and managed individually with plain `docker run`
(no `docker-compose` needed for this — that file in the repo is for
local dev convenience only). Skip sections 2-3 entirely if you're using
this path.

### 4.1 Launch the instance

Same as section 3.1 (Ubuntu Server 24.04 LTS, security group open on 22
and 8080).

### 4.2 Install Docker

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

### 4.3 Get the code and build the image

```bash
git clone <your-repo-url>
cd student-manager
docker build -t student-manager:latest .
```

This uses the `Dockerfile` in the repo root: a multi-stage build that
compiles the jar with Maven in one throwaway layer, then copies just the
jar into a slim JRE image. Takes a couple minutes the first time.

### 4.4 Create a shared network

Container names only resolve as hostnames for other containers **on the
same Docker network** — this is the exact thing to know if you've hit a
`mydb`/hostname-not-found style error running containers separately
before:

```bash
docker network create student-manager-net
```

### 4.5 Run the database container

```bash
docker run -d \
  --name mydb \
  --network student-manager-net \
  -e MYSQL_ROOT_PASSWORD=root \
  -e MYSQL_DATABASE=students \
  -e MYSQL_USER=student_app \
  -e MYSQL_PASSWORD=change-me \
  -p 3306:3306 \
  mysql:8.0
```

Use a real password for `MYSQL_PASSWORD`, not `change-me`. MySQL takes
15-30 seconds to finish initializing on first boot — that's fine, see
4.7.

### 4.6 Run the app container

```bash
docker run -d \
  --name student-manager-app \
  --network student-manager-net \
  -e DB_HOST=mydb \
  -e DB_PORT=3306 \
  -e DB_NAME=students \
  -e DB_USERNAME=student_app \
  -e DB_PASSWORD=change-me \
  -p 8080:8080 \
  student-manager:latest
```

`DB_HOST=mydb` is the database container's `--name` from 4.5 - Docker's
built-in DNS resolves it to that container's IP, but only because both
containers are on `student-manager-net`.

### 4.7 Watch it self-heal

Since these are two independent containers, order isn't guaranteed - the
app container might well start before MySQL has finished initializing.
That's the resilience behavior mentioned at the top of this README in
action: visit `http://<EC2_PUBLIC_IP>:8080` right after step 4.6 and
you'll likely see "Waiting for the database..." for a few seconds, then
it flips over to the real UI on its own once MySQL is ready - no restart,
no re-run.

```bash
docker logs -f student-manager-app
```

You'll see periodic `Database not reachable yet... Retrying in 5s...`
lines until `Database connected - schema is ready.` appears.

### 4.8 Useful commands

```bash
docker ps                              # both containers running?
docker logs -f student-manager-app     # app logs
docker logs -f mydb                    # database logs
docker restart student-manager-app     # restart just the app
docker stop student-manager-app mydb   # stop both
docker start student-manager-app mydb  # start both again
```

To redeploy after a code change: `git pull`, `docker build -t
student-manager:latest .` again, then `docker stop student-manager-app
&& docker rm student-manager-app` and re-run the `docker run` command
from 4.6.

## Troubleshooting

- **Can't reach the app in a browser**: check the security group allows
  inbound 8080 (or 80) from your IP/anywhere, and that the service is
  actually running (`systemctl status student-manager`).
- **App fails to start with a DB connection error**: check `.env` values
  match what you created in step 3.3, and that MySQL is running
  (`systemctl status mysql`).
- **`Access denied for user 'root'@'localhost'`**: the app is trying to
  connect as `root` instead of `student_app`, which means it never picked
  up your `.env` file and silently fell back to the built-in `root`/`root`
  default (which won't work anyway — Ubuntu's `root@localhost` has no
  usable password over TCP). Check:
  - Running manually? You must `source` the file first: `set -a; source
    /opt/student-manager/.env; set +a` — a plain `java -jar ...` on its
    own ignores it.
  - Running via systemd? Confirm the unit is actually picking it up:
    `systemctl cat student-manager` should show `EnvironmentFile=/opt/student-manager/.env`.
    Then check the file exists at that exact path and is readable
    (`ls -l /opt/student-manager/.env`), with no typos in the variable
    names (`DB_USERNAME`, `DB_PASSWORD`, etc.).
  - After fixing `.env`, restart the service: `sudo systemctl restart student-manager`.
- **`ERROR 2026 (HY000): TLS/SSL error: self-signed certificate in certificate chain`** when using the `mysql` CLI directly (e.g. `mysql -u student_app -p -h 127.0.0.1`): MySQL's self-generated cert is self-signed, and the client refuses to trust it. For a local test connection, skip SSL: add `--ssl-mode=DISABLED` to the command. This doesn't affect the app itself — `application.properties` already sets `useSSL=false` in the JDBC URL. Note this only happens over TCP (`-h 127.0.0.1`); a socket connection (`mysql -u ... -p` with no `-h`) never negotiates SSL at all.
- **Changed the jar and want to redeploy**: `scp` the new jar over the
  old one at `/opt/student-manager/student-manager.jar`, then
  `sudo systemctl restart student-manager`.
