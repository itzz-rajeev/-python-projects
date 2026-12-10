"""CRUD layer: all database reads and writes live here.

Routers call these functions; these functions use the Session. They raise
AppError subclasses, never HTTPException, so they don't depend on FastAPI.

Java comparison: the Repository + Service layers.
"""
