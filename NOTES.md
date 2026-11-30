# Allday Project Notes

## Why

I always used a TODO app shared with my family for shopping and shared notes.

What I tried:

- **Wunderlist**: Microsoft bought it, then killed it. Microsoft made To Do available to all, and is now killing that too (enterprise only).
- **Microsoft To Do**: going enterprise-only.
- **Nextcloud Tasks**: the free client is dumb, annoying, and slow.
- **tasks.org**: free, but with a lot of limitations.
- **Google Tasks**: cannot share with others unless I log in with my account on every device.

## What

My requirements:

1. It has to work on:
   - Web
   - Mobile (Android)
   - Self-hosted from my server (preferably — no server does what I want)
2. It should be safe: secure communication, authentication, authorization.
3. Lightweight on client and server: no need for a monster for an easy task. Clients must be fast.
4. Immediate visibility of changes across every client: when working on a list in parallel, delay is not optimal.
5. Free.
6. Use the best language for backend and frontend code.

## How

1. I started using VS Code with KILO: <https://kilo.ai>. KILO is a great tool! Really. Then I started using **KiloCode CLI**.
2. I use **github.com** to share my code. I have Forgejo on my server, which is better than GitHub, but when sharing a project I'd rather not expose my server and bandwidth to others.
3. Go is the best language for server code at this scale: great on resources, readability, easy to maintain, good tests.

## Tools and technologies

- kilocode cli / kilo 
  - compared to claude-code, opencode, 
- github.com --> git
- WebSocket: to get changes in real time
- Go Lang as server
- api gateway: Apache apisix
- docker and compose files. inlcuding pushing to docker.io
- kilocode for android develoment: no android studio. even a mobile phone is optional. Emulator runs OK

## Thougths

- why kilocode/claude/... **cli** is good compared to full gui experince: you can focus on what's important.

## Overview

- **Android app:** <https://github.com/gthrepwood/allday>
- **Backend API:** <https://github.com/gthrepwood/allday_api>
- **Web backend:** <https://github.com/gthrepwood/allday_web>

## Web Interface

- Repository: <https://github.com/gthrepwood/allday_web>
- Local URL: <http://192.168.100.227:8082/list>
- Technologies:
  - REST API
  - WebSocket
  - Go

## Android App

- Repository: <https://github.com/gthrepwood/allday>
- Android 1.0 release: <https://github.com/gthrepwood/allday/releases/tag/android-1.0>
- Technologies:
  - REST API
  - WebSocket

## Backend Server

- API collection: <http://192.168.100.227:3002/crown/api_collection>
- Technologies:
  - Go
  - REST API
  - Apache APISIX API Gateway: <https://github.com/apache/apisix>

## Infrastructure

- Hosted on an Unraid NAS using Docker
- Dynamic DNS: <https://freeddns.dynu.com>
- SWAG (Secure Web Application Gateway)
  - ZeroSSL certificates
- DNS: `192.168.100.227`

## Development

- Vibe coding with KiloCode CLI