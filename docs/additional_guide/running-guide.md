SmartParking — Expanded Run Guides

Overview
- This document explains how to run and test the project locally using IntelliJ (recommended), VSCode/Antigravity-style IDEs, Tomcat, and Postman. It covers JDK selection (JDK8 vs modern), Ant usage, Tomcat deployment, Vite frontend dev server, and validation steps.

System assumptions (default)
- JDK 8 available (project historically uses Java 8). The machine also has JDK 25 — use JDK 8 for building the project unless you know later changes require a newer JDK.
- Local Tomcat (9+) installed and available (default port 8080).
- Node >=16 and npm installed for frontend (Vite + TypeScript). Use Node 18+ recommended for the provided devDeps.
- Ant CLI available on PATH.

IntelliJ (recommended)
1. Open project
   - File → Open... → select repository root (folder containing build.xml). Open as project.
2. SDK and language level
   - File → Project Structure → Project SDK → add JDK 8 and select it.
   - Set Project language level to 8.
3. Ant integration
   - View → Tool Windows → Ant Build → + → select build.xml at repo root.
   - The nbproject/build-impl.xml contains targets used by NetBeans. Common targets: clean, jar, dist, run.
4. Build & create artifact
   - Run Ant target: ant -f build.xml dist (creates dist/*.war or build/web). If using Ant tool window, run dist target directly.
5. Tomcat run configuration
   - Run → Edit Configurations → + → Tomcat Server → Local.
   - In Deployment tab add: Artifact → Choose "Exploded: <webapp>" or point the WAR produced by dist.
   - Use JDK 8 for this run configuration.
   - Start Tomcat from IntelliJ; check console for startup logs and application context path (should be /Parking_Slot if deployed that way).
6. Frontend (React) in IntelliJ
   - Open Terminal (in project) → cd SmartParking
   - npm ci (or npm install)
   - npm run dev → Vite serves at http://localhost:5173
   - The created SmartParking/vite.config.ts proxies /Parking_Slot and /api to backend (http://localhost:8080) by default.

VSCode / Antigravity
1. Open folder in VSCode.
2. Install recommended extensions: Java Extension Pack, Debugger for Chrome, Tomcat for Java.
3. Use provided tasks in .vscode/tasks.json (npm install, npm run dev, ant dist, ant run).
4. For Java/Tomcat deploy manually or use Tomcat extension to deploy the WAR produced by Ant.

Ant CLI (command-line)
- Build WAR: ant -f build.xml dist
- Clean: ant -f build.xml clean
- Run target (if configured): ant -f build.xml run

Tomcat deployment tips
- If Ant's dist produces a WAR under dist/, copy it to TOMCAT_HOME/webapps/ or use IntelliJ/Tomcat extension to deploy the artifact.
- Exploded deployment: point Tomcat to the build/web or build/exploded folder for faster edit cycles.
- Port conflict: if Tomcat is already bound to 8080, change Tomcat's server.xml or use an alternate port and update SmartParking baseUrl and vite proxy accordingly.

Node / Vite frontend
- From project root: cd SmartParking
- Install: npm ci
- Dev: npm run dev (Vite defaults to 5173)
- Build (production): npm run build (runs tsc -b && vite build)
- The vite.config.ts created in SmartParking proxies /Parking_Slot and /api to backend on localhost:8080. Change proxy target if backend uses a different port.

Validation & smoke tests
1. Backend: after deploying to Tomcat, confirm health by visiting: http://localhost:8080/Parking_Slot/ (or an admin page). Check logs for errors during startup.
2. API check (curl/Postman): curl "http://localhost:8080/Parking_Slot/api/v1/payment/slots" — returns JSON.
3. Frontend: visit http://localhost:5173 (Vite) or the deployed app at Tomcat context path.
4. Run Postman collection (docs/SmartParking.postman_collection.json) to run a smoke suite: login → profile → slot map → create booking → confirm mock payment.

Port and JDK notes
- JDK: build in JDK 8 for compatibility. If you must use JDK 17+, run tests to ensure no bytecode or library incompatibilities.
- Tomcat: 9+ recommended (servlet API used is javax.servlet 4.0.1 as referenced in nbproject).

Testing with Postman
- Import the collection (docs/SmartParking.postman_collection.json). Use the extended Postman guide in additionalguide/Postman-Extended-Guide.md for step-by-step test sequences.

Troubleshooting checklist (common issues)
- Ant not found: install Ant and add to PATH, or run Ant from IDE integrated Ant view.
- Node errors: delete node_modules and run npm ci; ensure Node version matches TypeScript/Vite requirements.
- 401 unauthorized: ensure token set in Postman or cookie SP_AUTH present. When using Vite proxy, authentication headers/cookies are forwarded if proxy is configured.
- 500 server errors: view Tomcat logs (catalina.out) and application logs under logs/ — examine stack traces for missing config or DB connectivity errors.

Recommended verification steps to finish merge work
1. Ensure merge produced no conflicts (already confirmed). Run ant -f build.xml dist locally.
2. Run npm ci && npm run build in SmartParking to ensure the TypeScript frontend compiles.
3. Run the Postman smoke collection and validate a few key endpoints.
