Overview
Included files are from my final year project, Focus Bubble which is a study app
built in Kotlin (Android). Kotlin is JVM-based and shares the same OOP
principles as Java.

---------------

Included Files & a bit about them

SessionLogic.kt — Core app logic. Pure functions for reward
calculations and penalties. Separated from UI/database for easy testing.

UserViewModel.kt — State management class. Connects the UI to
Firebase. Shows OOP structure with data classes and encapsulation.

SessionRunningScreen.kt — Timer screen.

SessionLogicTest.kt — 10 unit tests covering rewards, penalties,
and edge cases like preventing negative coin balances.

RegisterScreen.kt — Registration with input validation, Firebase
authentication, and error handling.

Note : You will see extensive use KDoc comments in the files, they are very detailed as this is required from my final year project.