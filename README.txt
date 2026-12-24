RECALL YOU — New Standalone Android Application
Application ID: com.recallyou.app
Initial app version: 1.0

This is a separate application identity. It can be installed alongside the older Task Hero app.
It uses a separate local preference store (recallyou_store), so it does not read or modify Task Hero data.

Theme palette:
LIGHT: background #F7F8FA; cards #FFFFFF; borders #E5E7EB; primary text #111827;
muted #4B5563; accent #3B5BDB; tint #EDF2FF.
DARK: background #0F1115; cards #181C24; borders #272D3A; primary text #F3F4F6;
muted #9CA3AF; accent #748FFC; tint #1E2746.
Theme selection: Follow phone settings / Light / Dark.

Features included in the source:
- Add Task and View Tasks screens
- One-time, daily, and selected-weekday recurring tasks
- Exact alarm scheduling and boot recovery receiver
- Push Time, notification Done and Remind in 10 min actions
- Daily timeline, calendar, weekly report
- Task duration, categories, focus mode
- Missed task indication and manual rescheduling
- Custom notification sound selection

Build:
1. Upload the contents of this project to a new GitHub repository.
2. Ensure .github/workflows/build.yml is present.
3. Open Actions and run Build RECALL YOU APK.
4. Download artifact recall-you-debug-apk.

Important:
Source-level preparation only. This project has not been compiled or tested on a physical Android device here.
Validate the GitHub Actions build, daily recurring reminders, exact-alarm permission, notification actions,
theme switching, sound selection, reboot recovery, and battery restrictions before relying on reminders.
