#!/bin/sh

# The generated .env contains database connection settings only. Runtime
# settings such as ports are read directly from the process environment.
printenv | grep -E '^DB_' > .env

echo "Generated database-only .env file."

# Execute the application
exec java -jar app.jar
