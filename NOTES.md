# Allday Project Notes

## Why

Reason why it was created. I always used TODO app shared with family. Shopping, shared notes. 

I used Wunderlist in past. Microsoft bought it. Killed it. Microsoft made Todo available to all. Now it's killing it. (make it only avaiable to enterprise users) .

Tried: 
- nextcloud todo: Free client it dumb, annoying, slow.
- tasks.org: free with limitations. Lot of limitation.
- Google Tasks: cannot share with people only if I log in with m,y account on every device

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
- Technology:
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

- Vibe coding with Kilocode CLI
