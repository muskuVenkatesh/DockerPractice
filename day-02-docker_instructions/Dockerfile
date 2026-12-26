FROM tomcat:10.1-jdk17

# Remove Tomcat's default apps so our LMS replaces the welcome page
RUN rm -rf /usr/local/tomcat/webapps/*

# Copy the Maven-built WAR as ROOT.war so the app opens at "/"
COPY target/lms-webapp.war /usr/local/tomcat/webapps/ROOT.war

# Document the port Tomcat listens on inside the container
EXPOSE 8080

# Start Tomcat in the foreground so the container stays alive
CMD ["catalina.sh", "run"]
