# R8 keep rules for the release build. Deliberately empty: kotlinx-serialization, coroutines, navigation and
# Metro-generated code ship their own consumer rules or need none. Add a rule only for a library that is reached
# reflectively (ServiceLoader), and justify it here. Broad -keep rules defeat shrinking.
