# Firestore compiler scope hotfix

Replace only firestore.rules. Original allow conditions and function bodies are preserved; helpers are scoped to the collections that call them, with subcollection matches flattened to equivalent full paths. Run the unchanged 274-case emulator suite before deploying. Production compiler acceptance has not been verified.
