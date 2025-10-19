import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.border.TitledBorder;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import javax.swing.table.TableRowSorter;
import java.sql.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.URI; // For mailto links
import java.net.URISyntaxException; // For mailto links
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Vector; // Used by DefaultTableModel
import java.util.stream.Collectors;
import java.util.Date; // For potential date fields later
import java.text.SimpleDateFormat; // For formatting dates if needed
import java.text.ParseException; // For parsing dates
import java.util.Map; // For text attributes map
import java.util.HashMap; // For text attributes map
import java.awt.font.TextAttribute; // For underline text attribute

// --- Data Classes (Should be top-level or in their own files in a larger project) ---

class User {
    private int userId;
    private String username;
    private String firstName;
    private String lastName;
    private String email;
    private String password; // Should be hashed in a real system
    private String role;

    public User(int userId, String username, String firstName, String lastName, String email, String password, String role) {
        this.userId = userId;
        this.username = username;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.password = password;
        this.role = role;
    }

    public User(String username, String firstName, String lastName, String email, String password, String role) {
        this(0, username, firstName, lastName, email, password, role);
    }

    public int getUserId() { return userId; }
    public String getUsername() { return username; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getName() { return firstName + " " + lastName; }
    public String getEmail() { return email; }
    public String getPassword() { return password; }
    public String getRole() { return role; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public void setEmail(String email) { this.email = email; }
    public void setRole(String role) { this.role = role; }
    public void setPassword(String password) { this.password = password; }
    public void setUsername(String username) { this.username = username; }


    @Override
    public String toString() {
        if (username == null || "Unassigned".equals(this.username)) return "Unassigned";
        if ("All Assignees".equals(this.username)) return "All Assignees";
        return getName() + " (" + username + ")";
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        User user = (User) obj;
        if (userId > 0 && user.userId > 0) return userId == user.userId;
        // For special objects like "Unassigned" or "All Assignees"
        if ( (this.username != null && this.username.equals(user.username)) &&
                (this.firstName == null || this.firstName.isEmpty()) && // Check if it's likely a special placeholder user
                (user.firstName == null || user.firstName.isEmpty()) ) {
            return true;
        }
        return this.username != null && this.username.equals(user.username);
    }

    @Override
    public int hashCode() {
        if (userId > 0) return Integer.hashCode(userId);
        // For special objects like "Unassigned" or "All Assignees"
        if ((this.firstName == null || this.firstName.isEmpty()) && this.username != null) {
            return this.username.hashCode();
        }
        return (username != null) ? username.hashCode() : 0;
    }
}

class Bug {
    private int id;
    private String title;
    private String description;
    private String status;
    private String assigneeUsername; // Stores actual username or NULL
    private String priority;
    private String reporter_username;
    private int projectId;
    private Date createdDate;
    private Date resolvedDate; // NEW FIELD
    private String stepsToReproduce;
    private String environment;
    private SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm");

    // Main constructor
    public Bug(int id, String title, String description, String initialStatus, String assigneeUsername,
               String priority, String reporter_username, int projectId,
               Date createdDate, Date resolvedDate, String stepsToReproduce, String environment) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.assigneeUsername = (assigneeUsername == null || assigneeUsername.trim().isEmpty() || "Unassigned".equalsIgnoreCase(assigneeUsername.trim())) ? null : assigneeUsername.trim();
        this.priority = priority;
        this.reporter_username = reporter_username;
        this.projectId = projectId;
        this.createdDate = createdDate;
        this.resolvedDate = resolvedDate; // Initialize resolvedDate
        this.stepsToReproduce = stepsToReproduce;
        this.environment = environment;
        this.status = initialStatus; // Set status last, so it can influence resolvedDate if needed
    }


    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getStatus() { return status; }
    public String getAssigneeUsername() {
        return (assigneeUsername == null || assigneeUsername.trim().isEmpty()) ? "Unassigned" : assigneeUsername;
    }
    public String getRawAssigneeUsername() { return assigneeUsername; }
    public String getPriority() { return priority; }
    public String getreporter_username() { return reporter_username; }
    public int getProjectId() { return projectId; }
    public Date getCreatedDate() { return createdDate; }
    public Date getResolvedDate() { return resolvedDate; } // NEW Getter
    public String getStepsToReproduce() { return stepsToReproduce; }
    public String getEnvironment() { return environment; }
    public String getFormattedCreatedDate() { return createdDate != null ? dateFormat.format(createdDate) : "N/A"; }
    public String getFormattedResolvedDate() { return resolvedDate != null ? dateFormat.format(resolvedDate) : "N/A"; } // NEW Formatter


    public void setStatus(String newStatus) {
        if (newStatus == null) return; // Should not happen, but guard
        if (this.status == null || !this.status.equalsIgnoreCase(newStatus)) {
            this.status = newStatus; // Set the new status first

            if ("RESOLVED".equalsIgnoreCase(this.status)) {
                // Only set to current time if it wasn't already resolved with a date
                // (e.g., loading a bug that is already resolved from DB)
                if (this.resolvedDate == null) {
                    this.resolvedDate = new Date();
                }
            } else {
                // If status is anything other than RESOLVED, clear the resolvedDate
                this.resolvedDate = null;
            }
        }
    }


    public void setAssigneeUsername(String assigneeUsername) {
        this.assigneeUsername = (assigneeUsername == null || assigneeUsername.trim().isEmpty() || "Unassigned".equalsIgnoreCase(assigneeUsername.trim())) ? null : assigneeUsername.trim();
    }
    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
    public void setPriority(String priority) { this.priority = priority; }
    public void setStepsToReproduce(String stepsToReproduce) { this.stepsToReproduce = stepsToReproduce; }
    public void setEnvironment(String environment) { this.environment = environment; }
    public void setProjectId(int projectId) { this.projectId = projectId; }
    public void setResolvedDate(Date resolvedDate) { this.resolvedDate = resolvedDate; } // NEW Setter

    @Override
    public String toString() {
        return "Bug #" + id + " - " + title;
    }
}

class Project {
    private int projectId;
    private String projectName;
    private String description;
    private String created_by_username;

    public Project(String projectName, String description, String created_by_username) {
        this.projectId = 0;
        this.projectName = projectName;
        this.description = description;
        this.created_by_username = created_by_username;
    }

    public Project(int id, String name, String desc, String created_by_username) {
        this.projectId = id;
        this.projectName = name;
        this.description = desc;
        this.created_by_username = created_by_username;
    }

    public Project(int id, String name, String desc) {
        this(id, name, desc, null);
    }

    public int getProjectId() { return projectId; }
    public String getProjectName() { return projectName; }
    public String getDescription() { return description; }
    public String getCreatedByUsername() { return created_by_username; }
    public void setProjectName(String projectName) { this.projectName = projectName; }
    public void setDescription(String description) { this.description = description; }
    public void setCreatedByUsername(String created_by_username) { this.created_by_username = created_by_username; }

    @Override
    public String toString() {
        if (this.projectId == -1 && "All Projects".equals(this.projectName)) return "All Projects";
        if (this.projectId == -1 && "No Projects Available".equals(this.projectName)) return "No Projects Available";
        if (this.projectId > 0 && this.projectName != null && !this.projectName.isEmpty()) return projectName;
        if (this.projectName != null) return this.projectName;
        return "Invalid Project Data";
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        Project project = (Project) obj;
        if (this.projectId > 0 && project.projectId > 0) return projectId == project.projectId;
        if (this.projectId == -1 && project.projectId == -1 && this.projectName != null) return this.projectName.equals(project.projectName);
        if (this.projectName != null) return this.projectName.equals(project.projectName);
        return false;
    }

    @Override
    public int hashCode() {
        if (this.projectId > 0) return Integer.hashCode(projectId);
        if (this.projectId == -1 && this.projectName != null) return this.projectName.hashCode();
        return (projectName != null) ? projectName.hashCode() : 0;
    }
}

// --- Bug Tracking System Logic ---
class BugTrackingSystem {
    private static final String URL = "jdbc:mysql://localhost:3306/bugtracker";
    private static final String USER = "root";
    private static final String PASSWORD = "Y8@r#T1p!vL9$zQw"; // Replace with your MySQL password

    public static Connection getConnection() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            System.err.println("MySQL JDBC Driver not found. Add it to your classpath.");
            throw new SQLException("MySQL JDBC Driver not found.", e);
        }
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    // --- Bug Management ---
    public Bug createBug(String title, String description, String priority, String reporter_username, int projectId,
                         String steps, String env, String assigneeUsername, String statusFromUI) {
        Project project = getProject(projectId);
        if (project == null) {
            System.err.println("Invalid Project ID: " + projectId + " for bug title: " + title);
            return null;
        }
        User reporter = getUserByUsername(reporter_username);
        if (reporter == null) {
            System.err.println("Invalid Reporter Username: " + reporter_username + " for bug title: " + title);
            return null;
        }
        if (assigneeUsername != null && !"Unassigned".equalsIgnoreCase(assigneeUsername) && !assigneeUsername.trim().isEmpty()) {
            User assignee = getUserByUsername(assigneeUsername);
            if (assignee == null) {
                System.err.println("Invalid Assignee Username: " + assigneeUsername + " for bug title: " + title);
                return null;
            }
        }

        // resolvedDate is handled by Bug class logic, will be NULL for new bugs typically, or set if status is RESOLVED
        String insertBugQuery = "INSERT INTO bugs (title, description, priority, reporter_username, projectId, " +
                "stepsToReproduce, environment, createdDate, status, assigneeUsername, resolvedDate) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"; // 11 columns

        String finalAssigneeForDb = (assigneeUsername == null || assigneeUsername.trim().isEmpty() || "Unassigned".equalsIgnoreCase(assigneeUsername.trim()))
                ? null : assigneeUsername.trim();

        java.sql.Timestamp dbCreatedTimestamp = new java.sql.Timestamp(new java.util.Date().getTime());
        Date initialResolvedDate = null;
        if ("RESOLVED".equalsIgnoreCase(statusFromUI)) {
            initialResolvedDate = new Date(); // Set current date if status is initially RESOLVED
        }


        try (Connection connection = getConnection();
             PreparedStatement stmt = connection.prepareStatement(insertBugQuery, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setString(1, title);
            stmt.setString(2, description);
            stmt.setString(3, priority);
            stmt.setString(4, reporter_username);
            stmt.setInt(5, projectId);
            stmt.setString(6, steps);
            stmt.setString(7, env);
            stmt.setTimestamp(8, dbCreatedTimestamp);
            stmt.setString(9, statusFromUI);

            if (finalAssigneeForDb == null) {
                stmt.setNull(10, Types.VARCHAR);
            } else {
                stmt.setString(10, finalAssigneeForDb);
            }

            if (initialResolvedDate == null) {
                stmt.setNull(11, Types.TIMESTAMP);
            } else {
                stmt.setTimestamp(11, new java.sql.Timestamp(initialResolvedDate.getTime()));
            }


            int affectedRows = stmt.executeUpdate();
            if (affectedRows > 0) {
                try (ResultSet generatedKeys = stmt.getGeneratedKeys()) {
                    if (generatedKeys.next()) {
                        int bugId = generatedKeys.getInt(1);
                        // Create bug object, status will ensure resolvedDate is consistent
                        Bug newBug = new Bug(bugId, title, description, statusFromUI, finalAssigneeForDb,
                                priority, reporter_username, projectId,
                                new Date(dbCreatedTimestamp.getTime()), // Convert SQL Timestamp to util.Date
                                null, // resolvedDate will be set by setStatus if needed
                                steps, env);
                        newBug.setStatus(statusFromUI); // Ensure resolvedDate is correctly set based on initial status
                        return newBug;
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("Error creating bug: " + e.getMessage());
            e.printStackTrace();
        }
        return null;
    }


    public Bug getBug(int bugId) {
        String query = "SELECT * FROM bugs WHERE bugId = ?";
        try (Connection connection = getConnection();
             PreparedStatement stmt = connection.prepareStatement(query)) {
            stmt.setInt(1, bugId);
            try (ResultSet resultSet = stmt.executeQuery()) {
                if (resultSet.next()) {
                    return new Bug(
                            resultSet.getInt("bugId"),
                            resultSet.getString("title"),
                            resultSet.getString("description"),
                            resultSet.getString("status"),
                            resultSet.getString("assigneeUsername"),
                            resultSet.getString("priority"),
                            resultSet.getString("reporter_username"),
                            resultSet.getInt("projectId"),
                            resultSet.getTimestamp("createdDate"),
                            resultSet.getTimestamp("resolvedDate"), // Get resolvedDate
                            resultSet.getString("stepsToReproduce"),
                            resultSet.getString("environment")
                    );
                }
            }
        } catch (SQLException e) {
            System.err.println("Error fetching bug with ID " + bugId + ": " + e.getMessage());
            e.printStackTrace();
        }
        return null;
    }

    private Bug createBugFromResultSet(ResultSet resultSet) throws SQLException {
        return new Bug(
                resultSet.getInt("bugId"),
                resultSet.getString("title"),
                resultSet.getString("description"),
                resultSet.getString("status"),
                resultSet.getString("assigneeUsername"),
                resultSet.getString("priority"),
                resultSet.getString("reporter_username"),
                resultSet.getInt("projectId"),
                resultSet.getTimestamp("createdDate"),
                resultSet.getTimestamp("resolvedDate"), // Get resolvedDate
                resultSet.getString("stepsToReproduce"),
                resultSet.getString("environment")
        );
    }

    public List<Bug> getAllBugs() {
        String query = "SELECT * FROM bugs ORDER BY bugId DESC";
        List<Bug> bugList = new ArrayList<>();
        try (Connection connection = getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(query)) {
            while (resultSet.next()) {
                bugList.add(createBugFromResultSet(resultSet));
            }
        } catch (SQLException e) {
            System.err.println("Error fetching all bugs: " + e.getMessage());
            e.printStackTrace();
        }
        return bugList;
    }

    public List<Bug> getBugsByProjectId(int projectId) {
        String query = "SELECT * FROM bugs WHERE projectId = ? ORDER BY bugId DESC";
        List<Bug> bugList = new ArrayList<>();
        try (Connection connection = getConnection();
             PreparedStatement stmt = connection.prepareStatement(query)) {
            stmt.setInt(1, projectId);
            try (ResultSet resultSet = stmt.executeQuery()) {
                while (resultSet.next()) {
                    bugList.add(createBugFromResultSet(resultSet));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error fetching bugs by project ID " + projectId + ": " + e.getMessage());
            e.printStackTrace();
        }
        return bugList;
    }

    public List<Bug> getBugsByAssignee(String assigneeUsername) {
        String query;
        if (assigneeUsername == null || "Unassigned".equalsIgnoreCase(assigneeUsername)) {
            query = "SELECT * FROM bugs WHERE assigneeUsername IS NULL ORDER BY bugId DESC";
        } else {
            query = "SELECT * FROM bugs WHERE assigneeUsername = ? ORDER BY bugId DESC";
        }

        List<Bug> bugList = new ArrayList<>();
        try (Connection connection = getConnection();
             PreparedStatement stmt = connection.prepareStatement(query)) {
            if (!(assigneeUsername == null || "Unassigned".equalsIgnoreCase(assigneeUsername))) {
                stmt.setString(1, assigneeUsername);
            }
            try (ResultSet resultSet = stmt.executeQuery()) {
                while (resultSet.next()) {
                    bugList.add(createBugFromResultSet(resultSet));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error fetching bugs by assignee " + assigneeUsername + ": " + e.getMessage());
            e.printStackTrace();
        }
        return bugList;
    }


    public List<Bug> getBugsByReporter(String reporter_username) {
        String query = "SELECT * FROM bugs WHERE reporter_username = ? ORDER BY bugId DESC";
        List<Bug> bugList = new ArrayList<>();
        try (Connection connection = getConnection();
             PreparedStatement stmt = connection.prepareStatement(query)) {
            stmt.setString(1, reporter_username);
            try (ResultSet resultSet = stmt.executeQuery()) {
                while (resultSet.next()) {
                    bugList.add(createBugFromResultSet(resultSet));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error fetching bugs by reporter " + reporter_username + ": " + e.getMessage());
            e.printStackTrace();
        }
        return bugList;
    }

    public boolean updateBug(Bug bugToUpdate) {
        if (bugToUpdate == null || bugToUpdate.getId() <= 0) return false;
        String sql = "UPDATE bugs SET title = ?, description = ?, priority = ?, status = ?, " +
                "assigneeUsername = ?, stepsToReproduce = ?, environment = ?, projectId = ?, resolvedDate = ? " +
                "WHERE bugId = ?"; // 9 fields to set, plus bugId for WHERE
        try (Connection conn = getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, bugToUpdate.getTitle());
            stmt.setString(2, bugToUpdate.getDescription());
            stmt.setString(3, bugToUpdate.getPriority());
            stmt.setString(4, bugToUpdate.getStatus());

            String rawAssignee = bugToUpdate.getRawAssigneeUsername();
            if (rawAssignee == null) {
                stmt.setNull(5, Types.VARCHAR);
            } else {
                stmt.setString(5, rawAssignee);
            }

            stmt.setString(6, bugToUpdate.getStepsToReproduce());
            stmt.setString(7, bugToUpdate.getEnvironment());
            stmt.setInt(8, bugToUpdate.getProjectId());

            if (bugToUpdate.getResolvedDate() == null) {
                stmt.setNull(9, Types.TIMESTAMP);
            } else {
                stmt.setTimestamp(9, new java.sql.Timestamp(bugToUpdate.getResolvedDate().getTime()));
            }
            stmt.setInt(10, bugToUpdate.getId()); // For WHERE bugId = ?

            int rowsAffected = stmt.executeUpdate();
            return rowsAffected > 0;
        } catch (SQLException e) {
            System.err.println("Error updating bug: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    public boolean updateBugStatus(int bugId, String newStatus) {
        Bug bugToUpdate = getBug(bugId);
        if (bugToUpdate == null) {
            System.err.println("Cannot update status for non-existent bug ID: " + bugId);
            return false;
        }
        bugToUpdate.setStatus(newStatus); // Set the status on the Bug object (this will also handle resolvedDate)
        return updateBug(bugToUpdate); // updateBug will save all fields including resolvedDate
    }


    public boolean assignBug(int bugId, String assigneeUsernameForDisplay) {
        String actualAssigneeForDb = assigneeUsernameForDisplay;
        if (assigneeUsernameForDisplay == null || assigneeUsernameForDisplay.trim().isEmpty() || "Unassigned".equalsIgnoreCase(assigneeUsernameForDisplay)) {
            actualAssigneeForDb = null;
        }

        Bug bug = getBug(bugId);
        if(bug == null){
            System.err.println("Bug with ID " + bugId + " not found for assignment.");
            return false;
        }
        String currentStatus = bug.getStatus();
        String newStatusOnAssignment = currentStatus;

        // Logic to change status upon assignment/unassignment
        if (actualAssigneeForDb == null) { // Unassigning
            if ("ASSIGNED".equalsIgnoreCase(currentStatus)) {
                newStatusOnAssignment = "NEW"; // Or "OPEN" or keep as is, depending on workflow
            }
        } else { // Assigning to someone
            if ("NEW".equalsIgnoreCase(currentStatus) || "REOPENED".equalsIgnoreCase(currentStatus)) {
                newStatusOnAssignment = "ASSIGNED";
            }
        }

        bug.setAssigneeUsername(actualAssigneeForDb);
        if(!currentStatus.equals(newStatusOnAssignment)){
            bug.setStatus(newStatusOnAssignment); // This will also update resolvedDate if status changes to/from RESOLVED
        }
        return updateBug(bug);
    }

    public boolean deleteBug(int bugId) {
        String sql = "DELETE FROM bugs WHERE bugId = ?";
        try (Connection conn = getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, bugId);
            int rowsAffected = stmt.executeUpdate();
            return rowsAffected > 0;
        } catch (SQLException e) {
            System.err.println("Error deleting bug: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    // --- User Management ---
    public User login(String username, String password) {
        String query = "SELECT * FROM users WHERE username = ? AND password = ?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(query)) {
            ps.setString(1, username);
            ps.setString(2, password);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return new User(
                        rs.getInt("userId"), rs.getString("username"), rs.getString("firstName"),
                        rs.getString("lastName"), rs.getString("email"), rs.getString("password"),
                        rs.getString("role"));
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return null;
    }

    public List<User> getAllUsers() {
        String query = "SELECT * FROM users WHERE userId > 0";
        List<User> users = new ArrayList<>();
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(query)) {
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                users.add(new User(
                        rs.getInt("userId"), rs.getString("username"), rs.getString("firstName"),
                        rs.getString("lastName"), rs.getString("email"), rs.getString("password"),
                        rs.getString("role")));
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return users;
    }

    public List<User> getUsersByRole(String role) {
        String query = "SELECT * FROM users WHERE role = ? AND userId > 0 ORDER BY firstName, lastName";
        List<User> users = new ArrayList<>();
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(query)) {
            ps.setString(1, role);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                users.add(new User(
                        rs.getInt("userId"), rs.getString("username"), rs.getString("firstName"),
                        rs.getString("lastName"), rs.getString("email"), rs.getString("password"),
                        rs.getString("role")));
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return users.stream().sorted(Comparator.comparing(User::getName)).collect(Collectors.toList());
    }

    public User getUser(int userId) {
        String query = "SELECT * FROM users WHERE userId = ?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(query)) {
            ps.setInt(1, userId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return new User(
                        rs.getInt("userId"), rs.getString("username"), rs.getString("firstName"),
                        rs.getString("lastName"), rs.getString("email"), rs.getString("password"),
                        rs.getString("role"));
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return null;
    }

    public User getUserByUsername(String username) {
        if (username == null || "Unassigned".equalsIgnoreCase(username) || "All Assignees".equalsIgnoreCase(username)) return null;
        String query = "SELECT * FROM users WHERE username = ? AND userId > 0";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(query)) {
            ps.setString(1, username.trim());
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return new User(
                        rs.getInt("userId"), rs.getString("username"), rs.getString("firstName"),
                        rs.getString("lastName"), rs.getString("email"), rs.getString("password"),
                        rs.getString("role"));
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return null;
    }

    public boolean addUser(User user) {
        String checkUserSQL = "SELECT COUNT(*) FROM users WHERE username = ? OR email = ?";
        try (Connection conn = getConnection(); PreparedStatement psCheck = conn.prepareStatement(checkUserSQL)) {
            psCheck.setString(1, user.getUsername());
            psCheck.setString(2, user.getEmail());
            ResultSet rs = psCheck.executeQuery();
            if (rs.next() && rs.getInt(1) > 0) {
                System.err.println("Username or email already exists.");
                return false;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }

        String insertUserSQL = "INSERT INTO users (username, firstName, lastName, email, password, role) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(insertUserSQL)) {
            ps.setString(1, user.getUsername());
            ps.setString(2, user.getFirstName());
            ps.setString(3, user.getLastName());
            ps.setString(4, user.getEmail());
            ps.setString(5, user.getPassword());
            ps.setString(6, user.getRole());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean updateUser(User userToUpdate) {
        String checkEmailSQL = "SELECT COUNT(*) FROM users WHERE email = ? AND userId != ?";
        try (Connection conn = getConnection(); PreparedStatement psCheck = conn.prepareStatement(checkEmailSQL)) {
            psCheck.setString(1, userToUpdate.getEmail());
            psCheck.setInt(2, userToUpdate.getUserId());
            ResultSet rs = psCheck.executeQuery();
            if (rs.next() && rs.getInt(1) > 0) {
                System.err.println("Email " + userToUpdate.getEmail() + " is already in use by another user.");
                return false;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }

        String query = "UPDATE users SET firstName = ?, lastName = ?, email = ?, role = ? WHERE userId = ?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(query)) {
            ps.setString(1, userToUpdate.getFirstName());
            ps.setString(2, userToUpdate.getLastName());
            ps.setString(3, userToUpdate.getEmail());
            ps.setString(4, userToUpdate.getRole());
            ps.setInt(5, userToUpdate.getUserId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean deleteUser(int userId) {
        if (userId <= 0) return false;

        User userToDelete = getUser(userId);
        if (userToDelete == null) {
            System.err.println("User with ID " + userId + " not found for deletion.");
            return false;
        }
        String username = userToDelete.getUsername();

        String unassignBugsQuery = "UPDATE bugs SET assigneeUsername = NULL WHERE assigneeUsername = ?";
        String deleteUserQuery = "DELETE FROM users WHERE userId = ?";

        try (Connection connection = getConnection()) {
            connection.setAutoCommit(false);

            try (PreparedStatement unassignStmt = connection.prepareStatement(unassignBugsQuery)) {
                unassignStmt.setString(1, username);
                unassignStmt.executeUpdate();
            }

            try (PreparedStatement deleteStmt = connection.prepareStatement(deleteUserQuery)) {
                deleteStmt.setInt(1, userId);
                int rowsAffected = deleteStmt.executeUpdate();
                if (rowsAffected > 0) {
                    connection.commit();
                    return true;
                } else {
                    connection.rollback();
                    System.err.println("User deletion failed for userId " + userId + ", transaction rolled back.");
                    return false;
                }
            } catch (SQLException e) {
                connection.rollback();
                System.err.println("Error deleting user (rolled back): " + e.getMessage());
                e.printStackTrace();
                return false;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            System.err.println("Error in deleteUser transaction setup: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }


    // --- Project Management ---
    public List<Project> getAllProjects() {
        String query = "SELECT projectId, projectName, description, created_by_username FROM projects WHERE projectId > 0 ORDER BY projectName";
        List<Project> projectList = new ArrayList<>();
        try (Connection connection = getConnection();
             PreparedStatement ps = connection.prepareStatement(query);
             ResultSet resultSet = ps.executeQuery()) {
            while (resultSet.next()) {
                projectList.add(new Project(
                        resultSet.getInt("projectId"),
                        resultSet.getString("projectName"),
                        resultSet.getString("description"),
                        resultSet.getString("created_by_username")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return projectList;
    }

    public Project getProject(int projectIdValue) {
        String query = "SELECT projectId, projectName, description, created_by_username FROM projects WHERE projectId = ?";
        try (Connection connection = getConnection();
             PreparedStatement stmt = connection.prepareStatement(query)) {
            stmt.setInt(1, projectIdValue);
            try (ResultSet resultSet = stmt.executeQuery()) {
                if (resultSet.next()) {
                    return new Project(
                            resultSet.getInt("projectId"),
                            resultSet.getString("projectName"),
                            resultSet.getString("description"),
                            resultSet.getString("created_by_username"));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public boolean addProject(Project project) {
        if (project == null || project.getProjectName() == null || project.getProjectName().trim().isEmpty()) {
            System.err.println("Project name cannot be empty.");
            return false;
        }
        String checkProjectSQL = "SELECT COUNT(*) FROM projects WHERE projectName = ?";
        try (Connection conn = getConnection(); PreparedStatement psCheck = conn.prepareStatement(checkProjectSQL)) {
            psCheck.setString(1, project.getProjectName());
            ResultSet rs = psCheck.executeQuery();
            if (rs.next() && rs.getInt(1) > 0) {
                System.err.println("Project with name '" + project.getProjectName() + "' already exists.");
                return false;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }

        String insertProjectSQL = "INSERT INTO projects (projectName, description, created_by_username) VALUES (?, ?, ?)";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(insertProjectSQL)) {
            ps.setString(1, project.getProjectName());
            ps.setString(2, project.getDescription());
            ps.setString(3, project.getCreatedByUsername());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Error adding project: " + e.getMessage());
            if (e.getErrorCode() == 1062) {
                System.err.println("Duplicate entry for project name (this should have been caught by pre-check).");
            }
            e.printStackTrace();
            return false;
        }
    }

    // --- Reporting/Counting ---
    public String generateBugStatusSummary() {
        String query = "SELECT status, COUNT(*) AS status_count FROM bugs GROUP BY status";
        StringBuilder summary = new StringBuilder();
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(query)) {

            Map<String, Long> statusCounts = new HashMap<>();
            long totalBugs = 0;

            while (rs.next()) {
                String status = rs.getString("status");
                long count = rs.getLong("status_count");
                statusCounts.put(status.toUpperCase(), count);
                totalBugs += count;
            }

            String[] displayStatuses = {"NEW", "ASSIGNED", "IN_PROGRESS", "UNDER_REVIEW", "RESOLVED", "REOPENED", "CLOSED"};

            summary.append(String.format("Bug Status Summary (Total: %d):\n", totalBugs));
            summary.append("-----------------------------------\n");

            for (String statusKey : displayStatuses) {
                summary.append(String.format("  %-15s : %d\n", statusKey, statusCounts.getOrDefault(statusKey, 0L)));
            }

            for(Map.Entry<String, Long> entry : statusCounts.entrySet()){
                boolean found = false;
                for(String ds : displayStatuses) if(ds.equals(entry.getKey())) found = true;
                if(!found) summary.append(String.format("  %-15s : %d\n", entry.getKey(), entry.getValue()));
            }

        } catch (SQLException e) {
            e.printStackTrace();
            return "Error generating summary.";
        }
        return summary.toString();
    }

    public long countUsers() {
        String query = "SELECT COUNT(*) FROM users WHERE userId > 0";
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(query)) {
            if (rs.next()) return rs.getLong(1);
        } catch (SQLException e) { e.printStackTrace(); }
        return 0;
    }

    public long countProjects() {
        String query = "SELECT COUNT(*) FROM projects WHERE projectId > 0";
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(query)) {
            if (rs.next()) return rs.getLong(1);
        } catch (SQLException e) { e.printStackTrace(); }
        return 0;
    }
    public long countOpenBugs() {
        String query = "SELECT COUNT(*) FROM bugs WHERE status NOT IN ('CLOSED', 'RESOLVED')";
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(query)) {
            if (rs.next()) return rs.getLong(1);
        } catch (SQLException e) { e.printStackTrace(); }
        return 0;
    }

    public long countBugsByAssigneeAndStatus(String username, String status) {
        if (status == null) return 0;
        String query;

        if (username == null || "Unassigned".equalsIgnoreCase(username)) {
            query = "SELECT COUNT(*) FROM bugs WHERE assigneeUsername IS NULL AND status = ?";
        } else {
            query = "SELECT COUNT(*) FROM bugs WHERE assigneeUsername = ? AND status = ?";
        }

        try (Connection conn = getConnection(); PreparedStatement stmt = conn.prepareStatement(query)) {
            if (username == null || "Unassigned".equalsIgnoreCase(username)) {
                stmt.setString(1, status);
            } else {
                stmt.setString(1, username);
                stmt.setString(2, status);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return rs.getLong(1);
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return 0;
    }

    public long countOpenBugsByReporter(String username) {
        if (username == null) return 0;
        String query = "SELECT COUNT(*) FROM bugs WHERE reporter_username = ? AND status NOT IN ('CLOSED', 'RESOLVED')";
        try (Connection conn = getConnection(); PreparedStatement stmt = conn.prepareStatement(query)) {
            stmt.setString(1, username);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return rs.getLong(1);
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return 0;
    }
    public long countBugsByPriority(String priority) {
        if (priority == null) return 0;
        String query = "SELECT COUNT(*) FROM bugs WHERE priority = ?";
        try (Connection conn = getConnection(); PreparedStatement stmt = conn.prepareStatement(query)) {
            stmt.setString(1, priority);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return rs.getLong(1);
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return 0;
    }
}

// --- Main Application Frame ---
public class MainApplicationFrame {
    JFrame frame;
    CardLayout mainCardLayout;
    JPanel mainContainerPanel;

    CardLayout appCardLayout;
    JPanel roleSpecificContentPanel;

    JPanel topPanel;
    JPanel sidebarPanel;
    JPanel applicationPanel;

    BugTrackingSystem tracker;
    User currentUser = null;

    JLabel adminUserCountLabel, adminOpenBugCountLabel, adminProjectCountLabel;
    JLabel devAssignedCountLabel, devInProgressCountLabel, devResolvedCountLabel;
    JLabel testerReportedCountLabel, testerOpenReportsCountLabel;
    JLabel pmProjectCountLabel, pmTotalBugsCountLabel, pmCriticalBugsCountLabel;

    JPanel navLeftPanel;
    JPanel navRightPanel;
    JButton logoutButtonTop;

    private final SimpleDateFormat formInputDateFormat = new SimpleDateFormat("yyyy-MM-dd");
    private final SimpleDateFormat displayDateTimeFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm");


    static final Color COLOR_PRIMARY = new Color(0, 105, 217);
    static final Color COLOR_SECONDARY = new Color(86, 94, 100);
    static final Color COLOR_SUCCESS = new Color(34, 139, 34);
    static final Color COLOR_DANGER = new Color(204, 0, 0);
    static final Color COLOR_WARNING = new Color(255, 170, 0);
    static final Color COLOR_INFO = new Color(0, 153, 153);
    static final Color COLOR_LIGHT = new Color(248, 249, 250);
    static final Color COLOR_DARK = new Color(33, 37, 41);
    static final Color COLOR_HEADER_BG = new Color(52, 58, 64);
    static final Color COLOR_HEADER_FG = Color.WHITE;
    static final Color COLOR_NAV_BG = new Color(235, 238, 241);
    static final Color COLOR_SIDEBAR_BG = new Color(52, 58, 64);
    static final Color COLOR_SIDEBAR_FG = Color.WHITE;
    static final Color COLOR_SIDEBAR_HOVER = new Color(73, 80, 87);
    static final Color COLOR_BORDER = new Color(200, 200, 200);
    static final Color COLOR_PANEL_BACKGROUND = COLOR_LIGHT;
    static final Color COLOR_BUTTON_TEXT_DARK = Color.BLACK;
    static final Color COLOR_BUTTON_TEXT_LIGHT = Color.WHITE;
    static final Color COLOR_SUMMARY_CARD_BG = new Color(240, 248, 255);
    static final Color COLOR_SUMMARY_CARD_BORDER = new Color(173, 216, 230);

    static final Color COLOR_CONNECT_PAGE_OVERALL_BG = new Color(0x3498DB);
    static final Color COLOR_CONNECT_TEAM_CARD_BG = new Color(0xFFFFFF);
    static final Color COLOR_CONNECT_MENTOR_SQUARE_BG = new Color(0xEAF2F8);
    static final Color COLOR_CONNECT_PAGE_TITLE_FG = Color.WHITE;
    static final Color COLOR_CONNECT_SECTION_TITLE_FG = new Color(0x2C3E50);
    static final Color COLOR_CONNECT_CARD_NAME_FG = new Color(0x2980B9);
    static final Color COLOR_CONNECT_CARD_ROLE_FG = new Color(0x7F8C8D);
    static final Color COLOR_CONNECT_CARD_INFO_FG = new Color(0x34495E);
    static final Color COLOR_CONNECT_CARD_EMAIL_FG = new Color(0x2980B9);
    static final Color COLOR_CONNECT_MENTOR_NAME_FG = new Color(0x2C3E50);
    static final Color COLOR_CONNECT_MENTOR_DETAILS_FG = new Color(0x34495E);
    static final Color COLOR_CONNECT_CARD_BORDER = new Color(0xAED6F1);
    static final Color COLOR_CONNECT_MENTOR_BORDER = new Color(0x2980B9);


    static final Font FONT_GENERAL = new Font("Segoe UI", Font.PLAIN, 14);
    static final Font FONT_BOLD = new Font("Segoe UI", Font.BOLD, 14);
    static final Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 24);
    static final Font FONT_HEADER = new Font("Segoe UI", Font.BOLD, 28);
    static final Font FONT_LABEL = new Font("Segoe UI", Font.PLAIN, 14);
    static final Font FONT_TABLE_HEADER = new Font("Segoe UI", Font.BOLD, 13);
    static final Font FONT_TABLE_CELL = new Font("Segoe UI", Font.PLAIN, 12);
    static final Font FONT_SIDEBAR = new Font("Segoe UI", Font.BOLD, 15);
    static final Font FONT_SUMMARY_TITLE = new Font("Segoe UI", Font.BOLD, 16);
    static final Font FONT_SUMMARY_VALUE = new Font("Segoe UI", Font.BOLD, 28);

    static final Font FONT_CONNECT_PAGE_TITLE = FONT_HEADER.deriveFont(30f);
    static final Font FONT_CONNECT_SECTION_TITLE = new Font("Segoe UI Semibold", Font.BOLD, 22);
    static final Font FONT_CONNECT_CARD_NAME = new Font("Segoe UI", Font.BOLD, 19);
    static final Font FONT_CONNECT_CARD_ROLE = new Font("Segoe UI", Font.ITALIC, 16);
    static final Font FONT_CONNECT_CARD_INFO = new Font("Segoe UI", Font.PLAIN, 15);
    static final Font FONT_MENTOR_NAME = new Font("Segoe UI Semibold", Font.BOLD, 22);
    static final Font FONT_MENTOR_DETAILS = new Font("Segoe UI", Font.PLAIN, 14);

    static final String HOME_PANEL = "Home";
    static final String LOGIN_PANEL = "Login";
    static final String REGISTER_PANEL = "Register";
    static final String ABOUT_PANEL = "About";
    static final String CONTACT_PANEL = "Contact";
    static final String CONNECT_PANEL = "Connect";
    static final String FEEDBACK_PANEL = "Feedback";
    static final String APP_PANEL = "Application";

    static final String ADMIN_DASHBOARD = "AdminDashboard";
    static final String ADMIN_USER_MGMT = "AdminUserMgmt";
    static final String ADMIN_BUG_ASSIGN = "AdminBugAssign";

    static final String DEV_DASHBOARD = "DeveloperDashboard";
    static final String DEV_MY_BUGS = "DeveloperMyBugs";

    static final String TESTER_DASHBOARD = "TesterDashboard";
    static final String TESTER_REPORT_BUG = "TesterReportBug";
    static final String TESTER_MY_REPORTS = "TesterMyReports";
    static final String TESTER_ALL_BUGS = "TesterAllBugs";

    static final String PM_DASHBOARD = "ProjectManagerDashboard";
    static final String PM_PROJECT_OVERVIEW = "ProjectManagerProjectOverview";
    static final String PM_BUG_TRACKING = "ProjectManagerBugTracking";
    static final String PM_REPORTS = "ProjectManagerReports";

    static final String PROJECT_LOGO_PATH = "images/th.jpeg";
    static final String COLLEGE_LOGO_PATH = "images/college.png";
    static final String HOME_IMAGE_PATH = "images/bg_blue.jpeg";

    static final String SANDHYA_IMAGE_PATH = "images/Sandhya.jpg";
    static final String MENTOR_IMAGE_PATH = "images/Ravikant.jpg";


    public MainApplicationFrame() {
        tracker = new BugTrackingSystem();
        formInputDateFormat.setLenient(false);
        displayDateTimeFormat.setLenient(false);


        frame = new JFrame("Bug Shield - Bug Tracking System");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(1280, 800);
        frame.setMinimumSize(new Dimension(1024, 700));
        frame.setLocationRelativeTo(null);

        JPanel frameContentPane = new JPanel(new BorderLayout());
        frameContentPane.setBackground(COLOR_CONNECT_PAGE_OVERALL_BG);
        frame.setContentPane(frameContentPane);

        topPanel = createTopPanel();
        frameContentPane.add(topPanel, BorderLayout.NORTH);

        mainContainerPanel = new JPanel();
        mainCardLayout = new CardLayout();
        mainContainerPanel.setLayout(mainCardLayout);
        mainContainerPanel.setOpaque(false);

        mainContainerPanel.add(getHomePage(), HOME_PANEL);
        mainContainerPanel.add(getLoginPage(), LOGIN_PANEL);
        mainContainerPanel.add(getRegisterPage(), REGISTER_PANEL);
        mainContainerPanel.add(getAboutPage(), ABOUT_PANEL);
        mainContainerPanel.add(getContactPage(), CONTACT_PANEL);
        mainContainerPanel.add(getConnectPage(), CONNECT_PANEL);
        mainContainerPanel.add(getFeedbackPage(), FEEDBACK_PANEL);

        applicationPanel = new JPanel(new BorderLayout());
        applicationPanel.setOpaque(false);
        mainContainerPanel.add(applicationPanel, APP_PANEL);

        roleSpecificContentPanel = new JPanel();
        appCardLayout = new CardLayout(5,5);
        roleSpecificContentPanel.setLayout(appCardLayout);
        roleSpecificContentPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
        roleSpecificContentPanel.setBackground(COLOR_PANEL_BACKGROUND);
        roleSpecificContentPanel.setOpaque(true);


        frameContentPane.add(mainContainerPanel, BorderLayout.CENTER);

        JPanel footerPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 5));
        footerPanel.setBackground(new Color(52, 58, 64));
        footerPanel.setOpaque(true);
        footerPanel.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, COLOR_NAV_BG.darker()));
        JLabel developerLabel = new JLabel("Developed By: Sandhya");
        developerLabel.setFont(FONT_GENERAL.deriveFont(12f));
        developerLabel.setForeground(COLOR_LIGHT.brighter());
        footerPanel.add(developerLabel);
        frameContentPane.add(footerPanel, BorderLayout.SOUTH);


        updateUIAfterLoginStatusChange(false);
        mainCardLayout.show(mainContainerPanel, HOME_PANEL);
        frame.setVisible(true);
    }

    private ImageIcon createImageIcon(String filePath, String description, int width, int height) {
        if (filePath == null || filePath.trim().isEmpty()) {
            System.err.println("Image path is null or empty for: " + description);
            return createPlaceholderIcon(description + "\n(No Path)", width, height);
        }
        try {
            File imgFile = new File(filePath);
            if (imgFile.exists() && imgFile.canRead()) {
                BufferedImage img = ImageIO.read(imgFile);
                if (img != null) {
                    Image scaledImage = img.getScaledInstance(width, height, Image.SCALE_SMOOTH);
                    return new ImageIcon(scaledImage, description);
                } else {
                    System.err.println("Couldn't read image file (format/corrupt?): " + filePath);
                }
            } else {
                System.err.println("Couldn't find/read file: " + filePath +
                        " (Absolute Path: " + imgFile.getAbsolutePath() +
                        ", Exists: " + imgFile.exists() +
                        ", Readable: " + imgFile.canRead() + ")");
            }
        } catch (IOException e) {
            System.err.println("IOException reading image: " + filePath + " - " + e.getMessage());
        } catch (Exception e) {
            System.err.println("General error loading image: " + filePath + " - " + e.getMessage());
            e.printStackTrace();
        }
        return createPlaceholderIcon(description + "\n(Load Error)", width, height);
    }

    private ImageIcon createPlaceholderIcon(String text, int width, int height) {
        BufferedImage placeholder = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = placeholder.createGraphics();
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        g2d.setColor(Color.LIGHT_GRAY);
        g2d.fillRect(0, 0, width, height);
        g2d.setColor(Color.DARK_GRAY);
        g2d.setFont(new Font("SansSerif", Font.PLAIN, 10));
        FontMetrics fm = g2d.getFontMetrics();

        String[] lines = text.split("\n");
        int lineHeight = fm.getHeight();
        int totalTextHeight = lines.length * lineHeight + (lines.length -1) * 2;
        int yOffset = (height - totalTextHeight) / 2 + fm.getAscent();

        for (String line : lines) {
            int stringWidth = fm.stringWidth(line);
            int x = Math.max(2, (width - stringWidth) / 2);
            g2d.drawString(line, x, yOffset);
            yOffset += lineHeight + 2;
        }
        g2d.setColor(Color.GRAY);
        g2d.drawRect(0, 0, width - 1, height - 1);
        g2d.dispose();
        return new ImageIcon(placeholder, text);
    }


    private JPanel createTopPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(COLOR_HEADER_BG);
        panel.setOpaque(true);

        ImageIcon collegeLogo = createImageIcon(COLLEGE_LOGO_PATH, "College Logo", 50, 50);
        JLabel collegeLogoLabel = new JLabel(collegeLogo);
        collegeLogoLabel.setBorder(new EmptyBorder(5, 15, 5, 10));
        panel.add(collegeLogoLabel, BorderLayout.WEST);

        JPanel headerTitlePanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        headerTitlePanel.setOpaque(false);
        JLabel titleLabel = new JLabel("Bug Shield - Smart Bug Tracking");
        titleLabel.setFont(FONT_HEADER);
        titleLabel.setForeground(COLOR_HEADER_FG);
        headerTitlePanel.add(titleLabel);
        panel.add(headerTitlePanel, BorderLayout.CENTER);

        ImageIcon projectLogo = createImageIcon(PROJECT_LOGO_PATH, "Project Logo", 50, 50);
        JLabel projectLogoLabel = new JLabel(projectLogo);
        projectLogoLabel.setBorder(new EmptyBorder(5, 10, 5, 15));
        panel.add(projectLogoLabel, BorderLayout.EAST);

        JPanel navAreaPanel = new JPanel(new BorderLayout(20,0));
        navAreaPanel.setBorder(new EmptyBorder(5, 15, 5, 15));
        navAreaPanel.setOpaque(false);

        navLeftPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        navLeftPanel.setOpaque(false);
        navRightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 5));
        navRightPanel.setOpaque(false);

        navAreaPanel.add(navLeftPanel, BorderLayout.WEST);
        navAreaPanel.add(navRightPanel, BorderLayout.EAST);
        panel.add(navAreaPanel, BorderLayout.SOUTH);
        panel.setBorder(BorderFactory.createMatteBorder(0,0,2,0, COLOR_NAV_BG.darker()));

        return panel;
    }


    private void updateTopNavigation(boolean loggedIn) {
        navLeftPanel.removeAll();
        navRightPanel.removeAll();

        if (loggedIn) {
            JLabel welcomeLabel = new JLabel("Welcome, " + (currentUser != null ? currentUser.getFirstName() : "User") + "!");
            welcomeLabel.setFont(FONT_BOLD);
            welcomeLabel.setForeground(COLOR_HEADER_FG);
            navLeftPanel.add(welcomeLabel);

            logoutButtonTop = new JButton("Logout");
            styleButton(logoutButtonTop, COLOR_SECONDARY, COLOR_BUTTON_TEXT_LIGHT);
            logoutButtonTop.addActionListener(e -> performLogout());
            navRightPanel.add(logoutButtonTop);
        } else {
            JButton homeButtonNav = new JButton("Home");
            JButton loginButtonNav = new JButton("Login");
            JButton registerButtonNav = new JButton("Register");
            styleButton(homeButtonNav, COLOR_PRIMARY, COLOR_BUTTON_TEXT_LIGHT);
            styleButton(loginButtonNav, COLOR_SUCCESS, COLOR_BUTTON_TEXT_LIGHT);
            styleButton(registerButtonNav, COLOR_INFO, COLOR_BUTTON_TEXT_LIGHT);

            homeButtonNav.addActionListener(e -> mainCardLayout.show(mainContainerPanel, HOME_PANEL));
            loginButtonNav.addActionListener(e -> mainCardLayout.show(mainContainerPanel, LOGIN_PANEL));
            registerButtonNav.addActionListener(e -> mainCardLayout.show(mainContainerPanel, REGISTER_PANEL));

            navLeftPanel.add(homeButtonNav);
            navLeftPanel.add(loginButtonNav);
            navLeftPanel.add(registerButtonNav);

            JButton aboutButtonNav = new JButton("About");
            JButton contactButtonNav = new JButton("Contact Us");
            JButton connectButtonNav = new JButton("Connect");
            JButton feedbackButtonNav = new JButton("Feedback");

            styleButton(aboutButtonNav, COLOR_SECONDARY, COLOR_BUTTON_TEXT_LIGHT);
            styleButton(contactButtonNav, COLOR_SECONDARY, COLOR_BUTTON_TEXT_LIGHT);
            styleButton(connectButtonNav, COLOR_SECONDARY, COLOR_BUTTON_TEXT_LIGHT);
            styleButton(feedbackButtonNav, COLOR_SECONDARY, COLOR_BUTTON_TEXT_LIGHT);

            aboutButtonNav.addActionListener(e -> mainCardLayout.show(mainContainerPanel, ABOUT_PANEL));
            contactButtonNav.addActionListener(e -> mainCardLayout.show(mainContainerPanel, CONTACT_PANEL));
            connectButtonNav.addActionListener(e -> mainCardLayout.show(mainContainerPanel, CONNECT_PANEL));
            feedbackButtonNav.addActionListener(e -> mainCardLayout.show(mainContainerPanel, FEEDBACK_PANEL));

            navRightPanel.add(aboutButtonNav);
            navRightPanel.add(contactButtonNav);
            navRightPanel.add(connectButtonNav);
            navRightPanel.add(feedbackButtonNav);
        }
        navLeftPanel.revalidate(); navLeftPanel.repaint();
        navRightPanel.revalidate(); navRightPanel.repaint();
    }

    private JPanel createSidebarPanel(String role) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(COLOR_SIDEBAR_BG);
        panel.setOpaque(true);
        panel.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, COLOR_SIDEBAR_BG.brighter()));
        panel.setPreferredSize(new Dimension(220, frame.getHeight()));

        panel.add(Box.createRigidArea(new Dimension(0, 20)));

        switch (role) {
            case "Admin":
                panel.add(createSidebarButton("Dashboard", e -> appCardLayout.show(roleSpecificContentPanel, ADMIN_DASHBOARD)));
                panel.add(Box.createRigidArea(new Dimension(0, 5)));
                panel.add(createSidebarButton("User Management", e -> appCardLayout.show(roleSpecificContentPanel, ADMIN_USER_MGMT)));
                panel.add(Box.createRigidArea(new Dimension(0, 5)));
                panel.add(createSidebarButton("Assign Bugs", e -> appCardLayout.show(roleSpecificContentPanel, ADMIN_BUG_ASSIGN)));
                break;
            case "Developer":
                panel.add(createSidebarButton("Dashboard", e -> appCardLayout.show(roleSpecificContentPanel, DEV_DASHBOARD)));
                panel.add(Box.createRigidArea(new Dimension(0, 5)));
                panel.add(createSidebarButton("My Assigned Bugs", e -> appCardLayout.show(roleSpecificContentPanel, DEV_MY_BUGS)));
                break;
            case "Tester":
                panel.add(createSidebarButton("Dashboard", e -> appCardLayout.show(roleSpecificContentPanel, TESTER_DASHBOARD)));
                panel.add(Box.createRigidArea(new Dimension(0, 5)));
                panel.add(createSidebarButton("Report New Bug", e -> appCardLayout.show(roleSpecificContentPanel, TESTER_REPORT_BUG)));
                panel.add(Box.createRigidArea(new Dimension(0, 5)));
                panel.add(createSidebarButton("My Reported Bugs", e -> appCardLayout.show(roleSpecificContentPanel, TESTER_MY_REPORTS)));
                panel.add(Box.createRigidArea(new Dimension(0, 5)));
                panel.add(createSidebarButton("View All Bugs", e -> appCardLayout.show(roleSpecificContentPanel, TESTER_ALL_BUGS)));
                break;
            case "ProjectManager":
                panel.add(createSidebarButton("Dashboard", e -> appCardLayout.show(roleSpecificContentPanel, PM_DASHBOARD)));
                panel.add(Box.createRigidArea(new Dimension(0, 5)));
                panel.add(createSidebarButton("Project Overview", e -> appCardLayout.show(roleSpecificContentPanel, PM_PROJECT_OVERVIEW)));
                panel.add(Box.createRigidArea(new Dimension(0, 5)));
                panel.add(createSidebarButton("Bug Tracking", e -> appCardLayout.show(roleSpecificContentPanel, PM_BUG_TRACKING)));
                panel.add(Box.createRigidArea(new Dimension(0, 5)));
                panel.add(createSidebarButton("Generate Reports", e -> appCardLayout.show(roleSpecificContentPanel, PM_REPORTS)));
                break;
        }

        panel.add(Box.createVerticalGlue());
        JButton logoutButtonSide = createSidebarButton("Logout", e -> performLogout());
        panel.add(logoutButtonSide);
        panel.add(Box.createRigidArea(new Dimension(0, 20)));

        return panel;
    }

    private JButton createSidebarButton(String text, ActionListener actionListener) {
        JButton button = new JButton(text);
        button.setFont(FONT_SIDEBAR);
        button.setForeground(COLOR_SIDEBAR_FG);
        button.setBackground(COLOR_SIDEBAR_BG);
        button.setOpaque(false);
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setBorder(new EmptyBorder(15, 25, 15, 25));
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, button.getPreferredSize().height + 10));

        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                button.setOpaque(true);
                button.setBackground(COLOR_SIDEBAR_HOVER);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                button.setOpaque(false);
                button.setBackground(COLOR_SIDEBAR_BG);
            }
        });

        if (actionListener != null) {
            button.addActionListener(actionListener);
        }
        return button;
    }

    private void styleButton(JButton button, Color bgColor, Color fgColor) {
        Color finalFgColor = (fgColor != null) ? fgColor : COLOR_BUTTON_TEXT_DARK;

        button.setFont(FONT_BOLD);
        button.setBackground(bgColor);
        button.setForeground(finalFgColor);
        button.setOpaque(true);
        button.setFocusPainted(false);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(bgColor.darker(), 1),
                new EmptyBorder(8, 18, 8, 18)
        ));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        Color hoverBgColor = bgColor.brighter();
        Color originalBgColor = bgColor;

        for (MouseListener ml : button.getMouseListeners()) {
            if (ml.getClass().getName().contains(this.getClass().getName() + "$")) {
                button.removeMouseListener(ml);
            }
        }

        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                button.setBackground(hoverBgColor);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                button.setBackground(originalBgColor);
            }
        });
    }

    private JPanel createSummaryCard(String title, JLabel valueLabel, Color bgColor) {
        JPanel card = new JPanel(new BorderLayout(5, 5));
        card.setBackground(bgColor);
        card.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(COLOR_SUMMARY_CARD_BORDER, 1, false),
                new EmptyBorder(10, 15, 10, 15)
        ));
        card.setOpaque(true);

        JLabel titleLabel = new JLabel(title, SwingConstants.CENTER);
        titleLabel.setFont(FONT_SUMMARY_TITLE);
        titleLabel.setForeground(COLOR_DARK);

        valueLabel.setFont(FONT_SUMMARY_VALUE);
        valueLabel.setForeground(COLOR_PRIMARY.darker());
        valueLabel.setHorizontalAlignment(SwingConstants.CENTER);

        card.add(titleLabel, BorderLayout.NORTH);
        card.add(valueLabel, BorderLayout.CENTER);

        card.setPreferredSize(new Dimension(180, 100));
        return card;
    }

    private void updateUIAfterLoginStatusChange(boolean loggedIn) {
        updateTopNavigation(loggedIn);

        applicationPanel.removeAll();
        roleSpecificContentPanel.removeAll();

        if (loggedIn && currentUser != null) {
            sidebarPanel = createSidebarPanel(currentUser.getRole());
            applicationPanel.add(sidebarPanel, BorderLayout.WEST);

            addRoleSpecificDashboards(currentUser.getRole());
            applicationPanel.add(roleSpecificContentPanel, BorderLayout.CENTER);

            mainCardLayout.show(mainContainerPanel, APP_PANEL);
            showDefaultRoleView(currentUser.getRole());

        } else {
            currentUser = null;
            mainCardLayout.show(mainContainerPanel, HOME_PANEL);
        }
        frame.getContentPane().validate();
        frame.getContentPane().repaint();
    }


    private void addRoleSpecificDashboards(String role) {
        roleSpecificContentPanel.removeAll();
        switch (role) {
            case "Admin":
                roleSpecificContentPanel.add(createAdminDashboardPanel(), ADMIN_DASHBOARD);
                roleSpecificContentPanel.add(createAdminUserManagementPanel(), ADMIN_USER_MGMT);
                roleSpecificContentPanel.add(createAdminBugAssignmentPanel(), ADMIN_BUG_ASSIGN);
                break;
            case "Developer":
                roleSpecificContentPanel.add(createDeveloperDashboardPanel(), DEV_DASHBOARD);
                roleSpecificContentPanel.add(createDeveloperMyBugsPanel(), DEV_MY_BUGS);
                break;
            case "Tester":
                roleSpecificContentPanel.add(createTesterDashboardPanel(), TESTER_DASHBOARD);
                roleSpecificContentPanel.add(createTesterReportBugPanel(), TESTER_REPORT_BUG);
                roleSpecificContentPanel.add(createTesterMyReportsPanel(), TESTER_MY_REPORTS);
                roleSpecificContentPanel.add(createTesterAllBugsPanel(), TESTER_ALL_BUGS);
                break;
            case "ProjectManager":
                roleSpecificContentPanel.add(createProjectManagerDashboardPanel(), PM_DASHBOARD);
                roleSpecificContentPanel.add(createProjectManagerProjectOverviewPanel(), PM_PROJECT_OVERVIEW);
                roleSpecificContentPanel.add(createProjectManagerBugTrackingPanel(), PM_BUG_TRACKING);
                roleSpecificContentPanel.add(createProjectManagerReportsPanel(), PM_REPORTS);
                break;
            default:
                JLabel errorLabel = new JLabel("Error: Unknown Role - No Dashboard Available");
                errorLabel.setForeground(COLOR_DANGER);
                errorLabel.setOpaque(true);
                errorLabel.setBackground(COLOR_PANEL_BACKGROUND);
                roleSpecificContentPanel.add(errorLabel, "Error");
        }
        roleSpecificContentPanel.revalidate();
        roleSpecificContentPanel.repaint();
    }

    private void showDefaultRoleView(String role) {
        switch (role) {
            case "Admin": appCardLayout.show(roleSpecificContentPanel, ADMIN_DASHBOARD); break;
            case "Developer": appCardLayout.show(roleSpecificContentPanel, DEV_DASHBOARD); break;
            case "Tester": appCardLayout.show(roleSpecificContentPanel, TESTER_DASHBOARD); break;
            case "ProjectManager": appCardLayout.show(roleSpecificContentPanel, PM_DASHBOARD); break;
            default: appCardLayout.show(roleSpecificContentPanel, "Error");
        }
    }

    private void performLogout() {
        int choice = JOptionPane.showConfirmDialog(frame,
                "Are you sure you want to logout?",
                "Logout Confirmation",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE);

        if (choice == JOptionPane.YES_OPTION) {
            currentUser = null;
            updateUIAfterLoginStatusChange(false);
            JOptionPane.showMessageDialog(frame, "You have been logged out.", "Logout", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private void styleInfoPagePanel(JPanel panel) {
        panel.setBorder(new EmptyBorder(40, 60, 40, 60));
        panel.setBackground(COLOR_PANEL_BACKGROUND);
        panel.setOpaque(true);
    }

    private void styleFormPagePanel(JPanel panel) {
        panel.setBorder(new EmptyBorder(30, 50, 30, 50));
        panel.setBackground(COLOR_PANEL_BACKGROUND);
        panel.setOpaque(true);
    }


    // --- Pre-Login Pages ---
    JPanel getHomePage() {
        JPanel panel = new JPanel(new BorderLayout(20, 20));
        styleInfoPagePanel(panel);
        panel.setBorder(new EmptyBorder(20, 40, 20, 40));

        JLabel title = new JLabel("Welcome to Bug Shield!");
        title.setFont(FONT_HEADER.deriveFont(32f));
        title.setHorizontalAlignment(SwingConstants.CENTER);
        title.setForeground(COLOR_PRIMARY.darker());
        panel.add(title, BorderLayout.NORTH);

        JPanel centerContainerPanel = new JPanel();
        centerContainerPanel.setLayout(new BoxLayout(centerContainerPanel, BoxLayout.Y_AXIS));
        centerContainerPanel.setOpaque(false);

        JPanel mainContent = new JPanel(new BorderLayout(20,10));
        mainContent.setOpaque(false);

        JTextArea descriptionText = new JTextArea(
                "Bug Shield helps teams track and manage software bugs effectively throughout the development lifecycle.\n\n" +
                        "I.What is a Bug?\n" +
                        "A software bug is an error, flaw, or fault in a computer program or system that causes it to produce an incorrect or unexpected result, or to behave in unintended ways.\n\n" +
                        "II.How Bugs Happen:\n" +
                        "Bugs can arise from mistakes in design, coding errors, misunderstandings of requirements, or complex interactions between different software components.\n\n" +
                        "III.The Bug Lifecycle in Bug Shield:\n" +
                        "   1.  Reporting: Testers find and report bugs with details (description, steps, environment, assignee, status, resolved date).\n" +
                        "   2.  Assignment: Admins or Project Managers assign the bug to a Developer (or it's pre-assigned).\n" +
                        "   3.  Resolution: Developers fix the bug and update its status (e.g., to 'Resolved'). The resolved date is automatically recorded.\n" +
                        "   4.  Verification: Testers verify the fix. If it works, the bug is 'Closed'. If not, it's 'Reopened'."
        );
        descriptionText.setFont(FONT_GENERAL.deriveFont(14f));
        descriptionText.setEditable(false);
        descriptionText.setLineWrap(true);
        descriptionText.setWrapStyleWord(true);
        descriptionText.setOpaque(false);
        descriptionText.setForeground(COLOR_DARK);
        descriptionText.setMargin(new Insets(5,5,5,5));

        JScrollPane textScrollPane = new JScrollPane(descriptionText);
        textScrollPane.setOpaque(false);
        textScrollPane.getViewport().setOpaque(false);
        textScrollPane.setBorder(BorderFactory.createEmptyBorder());
        textScrollPane.setPreferredSize(new Dimension(400, 230));
        textScrollPane.setMaximumSize(new Dimension(Integer.MAX_VALUE, 230));
        mainContent.add(textScrollPane, BorderLayout.CENTER);

        ImageIcon homeIcon = createImageIcon(HOME_IMAGE_PATH, "Bug Lifecycle Diagram", 200, 200);
        JLabel imageLabel = new JLabel(homeIcon);
        imageLabel.setHorizontalAlignment(SwingConstants.CENTER);
        imageLabel.setVerticalAlignment(SwingConstants.CENTER);
        imageLabel.setBorder(new EmptyBorder(10,10,10,10));
        mainContent.add(imageLabel, BorderLayout.EAST);

        centerContainerPanel.add(mainContent);
        centerContainerPanel.add(Box.createRigidArea(new Dimension(0, 25)));

        JPanel developerSectionPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 25, 15));
        developerSectionPanel.setOpaque(false);
        developerSectionPanel.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createEtchedBorder(), " Meet the Team ", TitledBorder.CENTER, TitledBorder.TOP,
                FONT_BOLD.deriveFont(16f), COLOR_DARK));

        String[][] developers = {
                {"Sandhya", SANDHYA_IMAGE_PATH},
                
        };
        int devImageSize = 100;
        for (String[] dev : developers) {
            JPanel devPanel = new JPanel();
            devPanel.setLayout(new BoxLayout(devPanel, BoxLayout.Y_AXIS));
            devPanel.setOpaque(false);
            devPanel.setBorder(BorderFactory.createEmptyBorder(5,5,5,5));
            devPanel.setPreferredSize(new Dimension(devImageSize + 40, devImageSize + 60));

            ImageIcon devIcon = createImageIcon(dev[1], dev[0] + "'s Photo", devImageSize, devImageSize);
            JLabel imgLabel = new JLabel(devIcon);
            imgLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

            JLabel nameLabel = new JLabel(dev[0]);
            nameLabel.setFont(FONT_BOLD);
            nameLabel.setForeground(COLOR_DARK);
            nameLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

            devPanel.add(imgLabel);
            devPanel.add(Box.createRigidArea(new Dimension(0, 8)));
            devPanel.add(nameLabel);
            developerSectionPanel.add(devPanel);
        }
        centerContainerPanel.add(developerSectionPanel);
        panel.add(centerContainerPanel, BorderLayout.CENTER);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 10));
        buttonPanel.setOpaque(false);

        JLabel buttonPromptLabel = new JLabel("Use the navigation above or the buttons below to get started!");
        buttonPromptLabel.setFont(FONT_GENERAL.deriveFont(14f));
        buttonPromptLabel.setForeground(COLOR_SECONDARY);


        JButton loginButton = new JButton("Login Now");
        JButton registerButton = new JButton("Register Account");
        styleButton(loginButton, COLOR_SUCCESS, COLOR_BUTTON_TEXT_LIGHT);
        styleButton(registerButton, COLOR_INFO, COLOR_BUTTON_TEXT_LIGHT);
        loginButton.addActionListener(e -> mainCardLayout.show(mainContainerPanel, LOGIN_PANEL));
        registerButton.addActionListener(e -> mainCardLayout.show(mainContainerPanel, REGISTER_PANEL));

        JPanel southPanelContainer = new JPanel(new BorderLayout(0,10));
        southPanelContainer.setOpaque(false);
        southPanelContainer.add(buttonPromptLabel, BorderLayout.NORTH);
        buttonPanel.add(loginButton);
        buttonPanel.add(registerButton);
        southPanelContainer.add(buttonPanel, BorderLayout.CENTER);

        panel.add(southPanelContainer, BorderLayout.SOUTH);

        return panel;
    }

    JPanel getAboutPage() {
        JPanel panel = new JPanel(new BorderLayout(10, 20));
        styleInfoPagePanel(panel);

        JLabel title = new JLabel("About Bug Shield");
        title.setFont(FONT_TITLE);
        title.setHorizontalAlignment(SwingConstants.CENTER);
        title.setForeground(COLOR_DARK);
        panel.add(title, BorderLayout.NORTH);

        JTextArea aboutText = new JTextArea(
                "Welcome to Bug Shield - An Efficient and Smart Bug Tracking System!\n\n" +
                        "This application facilitates streamlined software development by providing role-based access for effective bug management.\n\n" +
                        "Key Features:\n" +
                        "- Role-Based Dashboards (Admin, Developer, Tester, Project Manager).\n" +
                        "- User Management (Admin).\n" +
                        "- Bug Reporting (Tester) with options for pre-assignment, status.\n" +
                        "- Bug Assignment (Admin).\n" +
                        "- Bug Tracking and Status Updates (All Roles).\n" +
                        "- Bug Resolution Workflow (Developer -> Tester Verification) with automatic Resolved Date tracking.\n" +
                        "- Project Association (Basic).\n" +
                        "- Report Generation (Project Manager).\n" +
                        "- Secure Login (Simulation).\n\n" +
                        "Backend: MySQL Database Integration.\n" +
                        "Developed By: Sandhya\n" +
                        "Version: 6.3 (Resolved Date Tracking)"
        );
        aboutText.setFont(FONT_GENERAL);
        aboutText.setEditable(false);
        aboutText.setLineWrap(true);
        aboutText.setWrapStyleWord(true);
        aboutText.setBackground(COLOR_PANEL_BACKGROUND);
        aboutText.setForeground(COLOR_DARK);
        aboutText.setMargin(new Insets(10, 10, 10, 10));

        JScrollPane scrollPane = new JScrollPane(aboutText);
        scrollPane.setBorder(BorderFactory.createLineBorder(COLOR_BORDER));
        panel.add(scrollPane, BorderLayout.CENTER);

        return panel;
    }

    JPanel getContactPage() {
        JPanel panel = new JPanel(new GridBagLayout());
        styleFormPagePanel(panel);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel contactTitle = new JLabel("Contact Us");
        contactTitle.setFont(FONT_TITLE);
        contactTitle.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.insets = new Insets(10, 10, 30, 10);
        panel.add(contactTitle, gbc);

        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.gridwidth = 1;

        JLabel nameLabel = new JLabel("Your Name:");
        nameLabel.setFont(FONT_LABEL); nameLabel.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = 1; panel.add(nameLabel, gbc);
        JTextField nameField = new JTextField(30);
        nameField.setFont(FONT_GENERAL);
        gbc.gridx = 1; gbc.gridy = 1; panel.add(nameField, gbc);

        JLabel emailLabel = new JLabel("Your Email:");
        emailLabel.setFont(FONT_LABEL); emailLabel.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = 2; panel.add(emailLabel, gbc);
        JTextField emailField = new JTextField(30);
        emailField.setFont(FONT_GENERAL);
        gbc.gridx = 1; gbc.gridy = 2; panel.add(emailField, gbc);

        JLabel messageLabel = new JLabel("Message:");
        messageLabel.setFont(FONT_LABEL); messageLabel.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = 3; gbc.anchor = GridBagConstraints.NORTHWEST;
        panel.add(messageLabel, gbc);
        JTextArea messageArea = new JTextArea(6, 30);
        messageArea.setFont(FONT_GENERAL);
        messageArea.setLineWrap(true);
        messageArea.setWrapStyleWord(true);
        messageArea.setBorder(BorderFactory.createLineBorder(COLOR_BORDER));
        JScrollPane messageScroll = new JScrollPane(messageArea);
        gbc.gridx = 1; gbc.gridy = 3; gbc.fill = GridBagConstraints.BOTH;
        gbc.weightx = 1.0; gbc.weighty = 1.0;
        panel.add(messageScroll, gbc);

        JButton sendButton = new JButton("Send Message");
        styleButton(sendButton, COLOR_PRIMARY, COLOR_BUTTON_TEXT_LIGHT);
        sendButton.addActionListener(e -> {
            String name = nameField.getText();
            String email = emailField.getText();
            String message = messageArea.getText();
            if (!name.trim().isEmpty() && !email.trim().isEmpty() && !message.trim().isEmpty()) {
                if (email.contains("@") && email.contains(".")) {
                    JOptionPane.showMessageDialog(frame, "Thank you, " + name + "! (Simulation - message not sent)", "Message Sent (Simulated)", JOptionPane.INFORMATION_MESSAGE);
                    nameField.setText(""); emailField.setText(""); messageArea.setText("");
                } else {
                    JOptionPane.showMessageDialog(frame, "Invalid email address.", "Invalid Email", JOptionPane.WARNING_MESSAGE);
                }
            } else {
                JOptionPane.showMessageDialog(frame, "Please fill all fields.", "Incomplete Form", JOptionPane.WARNING_MESSAGE);
            }
        });

        JPanel buttonPanelContainer = new JPanel(new FlowLayout(FlowLayout.CENTER));
        buttonPanelContainer.setOpaque(false);
        buttonPanelContainer.add(sendButton);

        gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 2;
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.weighty = 0; gbc.weightx = 0;
        gbc.insets = new Insets(20, 10, 10, 10);
        panel.add(buttonPanelContainer, gbc);

        return panel;
    }

    private static final String[][] TEAM_MEMBERS_DATA_CONNECT = {
            {"Sandhya", "Team Lead / Full Stack", "231U1R1001", "sandhya.godugu@aurora.edu.in", "+91 6305004708", SANDHYA_IMAGE_PATH},
            
    };

    private static final String MENTOR_NAME_TEXT_CONNECT = "Mr. K. RaviKanth";
    private static final String MENTOR_DETAILS_TEXT_CONNECT =
            "B.Tech, M.Tech, (Ph.D.), FI2OR, UACEE, PMIFERP, LMIAENG, CSTA, IAO\n" +
                    "Assistant Professor, Department of CSE, SoE\n" +
                    "Coordinator/SPOC - Centre for Future Skills/ SIH/ Algorand Blockchain Club/ ICT Academy\n" +
                    "Aurora University";

    // Modified to accept phone number
    private JPanel createConnectMemberCard(String name, String role, String rollNumber, String email, String phone, String imagePath) {
        JPanel cardPanel = new JPanel();
        cardPanel.setLayout(new BoxLayout(cardPanel, BoxLayout.Y_AXIS));
        cardPanel.setBackground(COLOR_CONNECT_TEAM_CARD_BG);
        cardPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(COLOR_CONNECT_CARD_BORDER, 2, true),
                new EmptyBorder(20, 20, 20, 20)));
        // Adjusted preferred height slightly to accommodate phone number
        cardPanel.setPreferredSize(new Dimension(230, 390));
        cardPanel.setMinimumSize(new Dimension(220, 380));

        JLabel imageLabel = new JLabel(createImageIcon(imagePath, name + "'s Photo", 120, 120));
        imageLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        imageLabel.setBorder(BorderFactory.createLineBorder(COLOR_CONNECT_CARD_BORDER.darker(), 1));

        JLabel nameLabel = new JLabel(name);
        nameLabel.setFont(FONT_CONNECT_CARD_NAME);
        nameLabel.setForeground(COLOR_CONNECT_CARD_NAME_FG);
        nameLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel roleLabel = new JLabel(role);
        roleLabel.setFont(FONT_CONNECT_CARD_ROLE);
        roleLabel.setForeground(COLOR_CONNECT_CARD_ROLE_FG);
        roleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel rollNumberLabel = new JLabel("Roll No: " + rollNumber);
        rollNumberLabel.setFont(FONT_CONNECT_CARD_INFO);
        rollNumberLabel.setForeground(COLOR_CONNECT_CARD_INFO_FG);
        rollNumberLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel emailLabel = new JLabel("<html><u>" + email + "</u></html>");
        emailLabel.setFont(FONT_CONNECT_CARD_INFO);
        emailLabel.setForeground(COLOR_CONNECT_CARD_EMAIL_FG);
        emailLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        emailLabel.setCursor(new Cursor(Cursor.HAND_CURSOR));
        final String mailToEmail = email;
        emailLabel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                try {
                    if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.MAIL)) {
                        Desktop.getDesktop().mail(new URI("mailto:" + mailToEmail + "?subject=BugShield%20Query"));
                    } else {
                        JOptionPane.showMessageDialog(frame, "Desktop mail action not supported.", "Mail Error", JOptionPane.WARNING_MESSAGE);
                    }
                } catch (IOException | URISyntaxException ex) {
                    JOptionPane.showMessageDialog(frame, "Could not open email client for: " + mailToEmail, "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        });

        // Added phone label
        JLabel phoneLabel = new JLabel("Phone: " + phone);
        phoneLabel.setFont(FONT_CONNECT_CARD_INFO);
        phoneLabel.setForeground(COLOR_CONNECT_CARD_INFO_FG);
        phoneLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        cardPanel.add(imageLabel);
        cardPanel.add(Box.createVerticalStrut(15));
        cardPanel.add(nameLabel);
        cardPanel.add(Box.createVerticalStrut(8));
        cardPanel.add(roleLabel);
        cardPanel.add(Box.createVerticalStrut(12));
        cardPanel.add(rollNumberLabel);
        cardPanel.add(Box.createVerticalStrut(5));
        cardPanel.add(emailLabel);
        cardPanel.add(Box.createVerticalStrut(5)); // Spacing before phone
        cardPanel.add(phoneLabel); // Added phone label here
        cardPanel.add(Box.createVerticalGlue());

        return cardPanel;
    }

    private JPanel createConnectMentorSquareBox() {
        JPanel mentorOuterPanel = new JPanel(new GridBagLayout());
        mentorOuterPanel.setOpaque(false);
        mentorOuterPanel.setBorder(new EmptyBorder(20, 20, 20, 20));

        JPanel mentorSquareBox = new JPanel(new BorderLayout(10, 15));
        mentorSquareBox.setBackground(COLOR_CONNECT_MENTOR_SQUARE_BG);
        mentorSquareBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(COLOR_CONNECT_MENTOR_BORDER, 2),
                new EmptyBorder(25, 30, 25, 30)
        ));
        mentorSquareBox.setPreferredSize(new Dimension(400, 420));
        mentorSquareBox.setMaximumSize(new Dimension(450, 450));

        JLabel mentorImageLabel = new JLabel(createImageIcon(MENTOR_IMAGE_PATH, "Mentor's Photo", 150, 150));
        mentorImageLabel.setHorizontalAlignment(SwingConstants.CENTER);
        mentorImageLabel.setBorder(BorderFactory.createLineBorder(COLOR_CONNECT_MENTOR_BORDER.darker(), 1));
        mentorSquareBox.add(mentorImageLabel, BorderLayout.NORTH);

        JPanel detailsTextPanel = new JPanel();
        detailsTextPanel.setLayout(new BoxLayout(detailsTextPanel, BoxLayout.Y_AXIS));
        detailsTextPanel.setOpaque(false);

        JLabel mentorNameLabel = new JLabel(MENTOR_NAME_TEXT_CONNECT, SwingConstants.CENTER);
        mentorNameLabel.setFont(FONT_MENTOR_NAME);
        mentorNameLabel.setForeground(COLOR_CONNECT_MENTOR_NAME_FG);
        mentorNameLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        detailsTextPanel.add(Box.createVerticalStrut(10));
        detailsTextPanel.add(mentorNameLabel);
        detailsTextPanel.add(Box.createVerticalStrut(10));

        JTextArea mentorDetailsArea = new JTextArea(MENTOR_DETAILS_TEXT_CONNECT);
        mentorDetailsArea.setFont(FONT_MENTOR_DETAILS);
        mentorDetailsArea.setForeground(COLOR_CONNECT_MENTOR_DETAILS_FG);
        mentorDetailsArea.setEditable(false);
        mentorDetailsArea.setLineWrap(true);
        mentorDetailsArea.setWrapStyleWord(true);
        mentorDetailsArea.setOpaque(false);
        mentorDetailsArea.setAlignmentX(Component.CENTER_ALIGNMENT);
        mentorDetailsArea.setMaximumSize(new Dimension(380, Integer.MAX_VALUE));

        detailsTextPanel.add(mentorDetailsArea);
        mentorSquareBox.add(detailsTextPanel, BorderLayout.CENTER);

        GridBagConstraints gbc = new GridBagConstraints();
        mentorOuterPanel.add(mentorSquareBox, gbc);

        return mentorOuterPanel;
    }


    JPanel getConnectPage() {
        JPanel basePanel = new JPanel(new BorderLayout(10, 20));
        basePanel.setBackground(COLOR_CONNECT_PAGE_OVERALL_BG);
        basePanel.setBorder(new EmptyBorder(25, 25, 25, 25));

        JLabel title = new JLabel("Connect With Our Team");
        title.setFont(FONT_CONNECT_PAGE_TITLE);
        title.setHorizontalAlignment(SwingConstants.CENTER);
        title.setForeground(COLOR_CONNECT_PAGE_TITLE_FG);
        title.setBorder(new EmptyBorder(0,0,20,0));
        basePanel.add(title, BorderLayout.NORTH);

        JPanel mainContentScrollArea = new JPanel();
        mainContentScrollArea.setLayout(new BoxLayout(mainContentScrollArea, BoxLayout.Y_AXIS));
        mainContentScrollArea.setOpaque(false);

        JPanel teamMembersOuterPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        teamMembersOuterPanel.setOpaque(false);
        JPanel teamMembersGridPanel = new JPanel(new GridLayout(1, 4, 20, 20));
        teamMembersGridPanel.setOpaque(false);
        teamMembersGridPanel.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createEmptyBorder(15,0,15,0),
                "Our Development Team",
                TitledBorder.CENTER, TitledBorder.TOP,
                FONT_CONNECT_SECTION_TITLE, COLOR_CONNECT_SECTION_TITLE_FG
        ));

        // Updated loop to pass phone number to createConnectMemberCard
        for (String[] memberData : TEAM_MEMBERS_DATA_CONNECT) {
            teamMembersGridPanel.add(createConnectMemberCard(
                    memberData[0], // name
                    memberData[1], // role
                    memberData[2], // rollNumber
                    memberData[3], // email
                    memberData[4], // phone
                    memberData[5]  // imagePath
            ));
        }
        teamMembersOuterPanel.add(teamMembersGridPanel);
        mainContentScrollArea.add(teamMembersOuterPanel);
        mainContentScrollArea.add(Box.createVerticalStrut(40));

        JPanel mentorSectionPanel = createConnectMentorSquareBox();
        mentorSectionPanel.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createEmptyBorder(15,0,15,0),
                "Our Mentor",
                TitledBorder.CENTER, TitledBorder.TOP,
                FONT_CONNECT_SECTION_TITLE, COLOR_CONNECT_SECTION_TITLE_FG
        ));

        mainContentScrollArea.add(mentorSectionPanel);
        mainContentScrollArea.add(Box.createVerticalStrut(20));

        JScrollPane scrollPane = new JScrollPane(mainContentScrollArea);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scrollPane.setBorder(null);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.setOpaque(false);

        basePanel.add(scrollPane, BorderLayout.CENTER);

        return basePanel;
    }


    JPanel getFeedbackPage() {
        JPanel panel = new JPanel(new GridBagLayout());
        styleFormPagePanel(panel);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel feedbackTitle = new JLabel("Submit Feedback");
        feedbackTitle.setFont(FONT_TITLE); feedbackTitle.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.insets = new Insets(10, 10, 30, 10);
        panel.add(feedbackTitle, gbc);

        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.gridwidth = 1;

        JLabel nameLabel = new JLabel("Name (Optional):");
        nameLabel.setFont(FONT_LABEL); nameLabel.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = 1; panel.add(nameLabel, gbc);
        JTextField nameField = new JTextField(30);
        nameField.setFont(FONT_GENERAL);
        gbc.gridx = 1; gbc.gridy = 1; panel.add(nameField, gbc);

        JLabel emailLabel = new JLabel("Email (Optional):");
        emailLabel.setFont(FONT_LABEL); emailLabel.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = 2; panel.add(emailLabel, gbc);
        JTextField emailField = new JTextField(30);
        emailField.setFont(FONT_GENERAL);
        gbc.gridx = 1; gbc.gridy = 2; panel.add(emailField, gbc);

        JLabel ratingLabel = new JLabel("Overall Rating:");
        ratingLabel.setFont(FONT_LABEL); ratingLabel.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = 3; panel.add(ratingLabel, gbc);
        JComboBox<String> ratingCombo = new JComboBox<>(new String[]{"Select...", "5-Excellent", "4-Good", "3-Average", "2-Fair", "1-Poor"});
        ratingCombo.setFont(FONT_GENERAL);
        gbc.gridx = 1; gbc.gridy = 3; panel.add(ratingCombo, gbc);

        JLabel messageLabel = new JLabel("Feedback:");
        messageLabel.setFont(FONT_LABEL); messageLabel.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = 4; gbc.anchor = GridBagConstraints.NORTHWEST;
        panel.add(messageLabel, gbc);
        JTextArea messageArea = new JTextArea(6, 30);
        messageArea.setFont(FONT_GENERAL);
        messageArea.setLineWrap(true); messageArea.setWrapStyleWord(true);
        messageArea.setBorder(BorderFactory.createLineBorder(COLOR_BORDER));
        JScrollPane messageScroll = new JScrollPane(messageArea);
        gbc.gridx = 1; gbc.gridy = 4; gbc.fill = GridBagConstraints.BOTH;
        gbc.weightx = 1.0; gbc.weighty = 1.0;
        panel.add(messageScroll, gbc);

        JButton sendButton = new JButton("Submit Feedback");
        styleButton(sendButton, COLOR_PRIMARY, COLOR_BUTTON_TEXT_LIGHT);
        sendButton.addActionListener(e -> {
            String message = messageArea.getText();
            String rating = (String) ratingCombo.getSelectedItem();
            if (message.trim().isEmpty() || "Select...".equals(rating)) {
                JOptionPane.showMessageDialog(frame, "Please provide your feedback and select a rating.", "Incomplete Feedback", JOptionPane.WARNING_MESSAGE);
            } else {
                JOptionPane.showMessageDialog(frame, "Thank you for your feedback! (Simulation - feedback not actually sent)", "Feedback Submitted (Simulated)", JOptionPane.INFORMATION_MESSAGE);
                nameField.setText(""); emailField.setText(""); messageArea.setText("");
                ratingCombo.setSelectedIndex(0);
            }
        });

        JPanel buttonPanelContainer = new JPanel(new FlowLayout(FlowLayout.CENTER));
        buttonPanelContainer.setOpaque(false);
        buttonPanelContainer.add(sendButton);

        gbc.gridx = 0; gbc.gridy = 5; gbc.gridwidth = 2;
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.weighty = 0; gbc.weightx = 0;
        gbc.insets = new Insets(20, 10, 10, 10);
        panel.add(buttonPanelContainer, gbc);

        return panel;
    }

    JPanel getLoginPage() {
        JPanel panel = new JPanel(new GridBagLayout());
        styleFormPagePanel(panel);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel loginTitle = new JLabel("Bug Shield Login");
        loginTitle.setFont(FONT_TITLE);
        loginTitle.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.insets = new Insets(10, 10, 30, 10);
        panel.add(loginTitle, gbc);

        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.gridwidth = 1;

        JLabel userLabel = new JLabel("Username:");
        userLabel.setFont(FONT_LABEL); userLabel.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = 1; panel.add(userLabel, gbc);
        JTextField userField = new JTextField(25);
        userField.setFont(FONT_GENERAL);
        gbc.gridx = 1; gbc.gridy = 1; panel.add(userField, gbc);

        JLabel passLabel = new JLabel("Password:");
        passLabel.setFont(FONT_LABEL); passLabel.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = 2; panel.add(passLabel, gbc);
        JPasswordField passField = new JPasswordField(25);
        passField.setFont(FONT_GENERAL);
        gbc.gridx = 1; gbc.gridy = 2; panel.add(passField, gbc);

        JButton loginBtn = new JButton("Login");
        styleButton(loginBtn, COLOR_SUCCESS, COLOR_BUTTON_TEXT_LIGHT);

        JButton registerRedirectBtn = new JButton("New User? Register Here");
        registerRedirectBtn.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        registerRedirectBtn.setForeground(COLOR_PRIMARY);
        registerRedirectBtn.setBorderPainted(false);
        registerRedirectBtn.setContentAreaFilled(false);
        registerRedirectBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        registerRedirectBtn.setFocusPainted(false);
        registerRedirectBtn.setOpaque(false);

        registerRedirectBtn.addMouseListener(new MouseAdapter() {
            Font originalFont = registerRedirectBtn.getFont();
            Map<TextAttribute, Object> attributes = new HashMap<>(originalFont.getAttributes());
            {
                attributes.put(TextAttribute.UNDERLINE, TextAttribute.UNDERLINE_ON);
            }
            Font underlinedFont = originalFont.deriveFont(attributes);

            @Override public void mouseEntered(MouseEvent e) { registerRedirectBtn.setFont(underlinedFont); }
            @Override public void mouseExited(MouseEvent e) { registerRedirectBtn.setFont(originalFont); }
        });

        loginBtn.addActionListener(e -> performLogin(userField, passField));
        passField.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    performLogin(userField, passField);
                }
            }
        });
        registerRedirectBtn.addActionListener(e -> mainCardLayout.show(mainContainerPanel, REGISTER_PANEL));

        JPanel buttonPanelContainer = new JPanel(new FlowLayout(FlowLayout.CENTER));
        buttonPanelContainer.setOpaque(false);
        buttonPanelContainer.add(loginBtn);
        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.insets = new Insets(20, 10, 5, 10);
        panel.add(buttonPanelContainer, gbc);

        gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.insets = new Insets(5, 10, 10, 10);
        panel.add(registerRedirectBtn, gbc);

        return panel;
    }

    private void performLogin(JTextField userField, JPasswordField passField) {
        String username = userField.getText().trim();
        String password = new String(passField.getPassword());

        if (username.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Please enter both Username and Password.", "Login Failed", JOptionPane.ERROR_MESSAGE);
            return;
        }
        currentUser = tracker.login(username, password);
        if (currentUser != null) {
            JOptionPane.showMessageDialog(frame, "Login Successful! Welcome, " + currentUser.getFirstName() + ".", "Login Success", JOptionPane.INFORMATION_MESSAGE);
            updateUIAfterLoginStatusChange(true);
            userField.setText("");
            passField.setText("");
        } else {
            JOptionPane.showMessageDialog(frame, "Invalid Username or Password.", "Login Failed", JOptionPane.ERROR_MESSAGE);
            passField.setText("");
            passField.requestFocusInWindow();
        }
    }

    JPanel getRegisterPage() {
        JPanel panel = new JPanel(new GridBagLayout());
        styleFormPagePanel(panel);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 8, 8, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        int y = 0;

        JLabel regTitle = new JLabel("User Registration");
        regTitle.setFont(FONT_TITLE);
        regTitle.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = y++; gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.insets = new Insets(8, 8, 25, 8);
        panel.add(regTitle, gbc);

        gbc.gridwidth = 1;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(8, 8, 8, 8);

        JLabel fnLabel = new JLabel("First Name*:");
        fnLabel.setFont(FONT_LABEL); fnLabel.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = y; panel.add(fnLabel, gbc);
        JTextField firstName = new JTextField(25);
        firstName.setFont(FONT_GENERAL);
        gbc.gridx = 1; gbc.gridy = y++; panel.add(firstName, gbc);

        JLabel lnLabel = new JLabel("Last Name*:");
        lnLabel.setFont(FONT_LABEL); lnLabel.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = y; panel.add(lnLabel, gbc);
        JTextField lastName = new JTextField(25);
        lastName.setFont(FONT_GENERAL);
        gbc.gridx = 1; gbc.gridy = y++; panel.add(lastName, gbc);

        JLabel emailLabel = new JLabel("Email*:");
        emailLabel.setFont(FONT_LABEL); emailLabel.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = y; panel.add(emailLabel, gbc);
        JTextField regEmail = new JTextField(25);
        regEmail.setFont(FONT_GENERAL);
        gbc.gridx = 1; gbc.gridy = y++; panel.add(regEmail, gbc);

        JLabel userLabel = new JLabel("Choose Username*:");
        userLabel.setFont(FONT_LABEL); userLabel.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = y; panel.add(userLabel, gbc);
        JTextField regUsername = new JTextField(25);
        regUsername.setFont(FONT_GENERAL);
        gbc.gridx = 1; gbc.gridy = y++; panel.add(regUsername, gbc);

        JLabel passLabel = new JLabel("Choose Password*:");
        passLabel.setFont(FONT_LABEL); passLabel.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = y; panel.add(passLabel, gbc);
        JPasswordField regPassword = new JPasswordField(25);
        regPassword.setFont(FONT_GENERAL);
        gbc.gridx = 1; gbc.gridy = y++; panel.add(regPassword, gbc);

        JLabel confirmPassLabel = new JLabel("Confirm Password*:");
        confirmPassLabel.setFont(FONT_LABEL); confirmPassLabel.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = y; panel.add(confirmPassLabel, gbc);
        JPasswordField regConfirmPassword = new JPasswordField(25);
        regConfirmPassword.setFont(FONT_GENERAL);
        gbc.gridx = 1; gbc.gridy = y++; panel.add(regConfirmPassword, gbc);

        JLabel roleLabel = new JLabel("Select Role*:");
        roleLabel.setFont(FONT_LABEL); roleLabel.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = y; panel.add(roleLabel, gbc);
        JComboBox<String> roleComboBox = new JComboBox<>(new String[]{"Tester", "Developer", "ProjectManager"});
        roleComboBox.setFont(FONT_GENERAL);
        gbc.gridx = 1; gbc.gridy = y++; panel.add(roleComboBox, gbc);

        JCheckBox terms = new JCheckBox("I accept the Terms and Conditions*");
        terms.setFont(FONT_LABEL);
        terms.setOpaque(false);
        terms.setForeground(COLOR_DARK);
        gbc.gridx = 0; gbc.gridy = y++; gbc.gridwidth = 2;
        panel.add(terms, gbc);
        gbc.gridwidth = 1;

        JButton submit = new JButton("Submit Registration");
        JButton reset = new JButton("Reset Form");
        styleButton(submit, COLOR_SUCCESS, COLOR_BUTTON_TEXT_LIGHT);
        styleButton(reset, COLOR_SECONDARY, COLOR_BUTTON_TEXT_LIGHT);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 0));
        btnPanel.setOpaque(false);
        btnPanel.add(submit);
        btnPanel.add(reset);
        gbc.gridx = 0; gbc.gridy = y++; gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.insets = new Insets(25, 8, 8, 8);
        panel.add(btnPanel, gbc);

        reset.addActionListener(e -> {
            firstName.setText(""); lastName.setText(""); regEmail.setText("");
            regUsername.setText(""); regPassword.setText(""); regConfirmPassword.setText("");
            roleComboBox.setSelectedIndex(0); terms.setSelected(false);
        });

        submit.addActionListener(e -> {
            String fn = firstName.getText().trim();
            String ln = lastName.getText().trim();
            String email = regEmail.getText().trim();
            String user = regUsername.getText().trim();
            String pass1 = new String(regPassword.getPassword());
            String pass2 = new String(regConfirmPassword.getPassword());
            String role = (String)roleComboBox.getSelectedItem();
            boolean acceptedTerms = terms.isSelected();

            if (fn.isEmpty() || ln.isEmpty() || email.isEmpty() || user.isEmpty() || pass1.isEmpty() || !acceptedTerms) {
                JOptionPane.showMessageDialog(frame, "Please fill all required fields (*) and accept terms.", "Incomplete Form", JOptionPane.WARNING_MESSAGE);
            } else if (!email.contains("@") || !email.contains(".")) {
                JOptionPane.showMessageDialog(frame, "Please enter a valid email address.", "Invalid Email", JOptionPane.WARNING_MESSAGE);
            } else if (!pass1.equals(pass2)) {
                JOptionPane.showMessageDialog(frame, "Passwords do not match!", "Password Mismatch", JOptionPane.ERROR_MESSAGE);
                regPassword.setText(""); regConfirmPassword.setText("");
                regPassword.requestFocusInWindow();
            } else if (pass1.length() < 6) {
                JOptionPane.showMessageDialog(frame, "Password must be at least 6 characters long.", "Weak Password", JOptionPane.WARNING_MESSAGE);
            }
            else {
                User newUser = new User(user, fn, ln, email, pass1, role);
                if (tracker.addUser(newUser)) {
                    JOptionPane.showMessageDialog(frame, "Registration Successful for " + user + "!\nPlease Login.", "Registration Complete", JOptionPane.INFORMATION_MESSAGE);
                    reset.doClick();
                    mainCardLayout.show(mainContainerPanel, LOGIN_PANEL);
                } else {
                    JOptionPane.showMessageDialog(frame, "Registration Failed. Username '" + user + "' or Email might already be taken.", "Registration Error", JOptionPane.ERROR_MESSAGE);
                    regUsername.requestFocusInWindow();
                }
            }
        });
        return panel;
    }

    // --- Role-Specific Panels ---
    private JPanel createDashboardBasePanel(String title, String backTargetPanelName) {
        JPanel basePanelWrapper = new JPanel(new BorderLayout(0,0));
        basePanelWrapper.setBackground(COLOR_PANEL_BACKGROUND);
        basePanelWrapper.setOpaque(true);
        basePanelWrapper.setBorder(new EmptyBorder(5, 5, 5, 5));

        JPanel contentContainer = new JPanel(new BorderLayout(10,10));
        contentContainer.setOpaque(false);

        TitledBorder titledBorder = BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(COLOR_BORDER),
                " " + title + " ",
                TitledBorder.LEFT, TitledBorder.TOP, FONT_BOLD, COLOR_DARK);
        contentContainer.setBorder(titledBorder);

        if (backTargetPanelName != null) {
            JPanel topActionPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
            topActionPanel.setOpaque(false);
            topActionPanel.setBorder(new EmptyBorder(0, 5, -5, 0));

            JButton backButton = new JButton("<- Back");
            backButton.setFont(FONT_LABEL.deriveFont(Font.BOLD));
            backButton.setForeground(COLOR_PRIMARY);
            backButton.setBorderPainted(false);
            backButton.setContentAreaFilled(false);
            backButton.setOpaque(false);
            backButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            String backTargetFriendlyName = backTargetPanelName.replaceAll("([A-Z])", " $1").replace("Dashboard", " Dashboard").trim();
            backButton.setToolTipText("Go back to " + backTargetFriendlyName);

            backButton.addActionListener(e -> appCardLayout.show(roleSpecificContentPanel, backTargetPanelName));
            topActionPanel.add(backButton);
            basePanelWrapper.add(topActionPanel, BorderLayout.NORTH);
        }
        basePanelWrapper.add(contentContainer, BorderLayout.CENTER);
        return contentContainer;
    }


    private JPanel createAdminDashboardPanel() {
        JPanel contentContainer = createDashboardBasePanel("Admin Dashboard", null);

        JPanel summaryPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 10));
        summaryPanel.setOpaque(false);

        adminUserCountLabel = new JLabel("0", SwingConstants.CENTER);
        adminOpenBugCountLabel = new JLabel("0", SwingConstants.CENTER);
        adminProjectCountLabel = new JLabel("0", SwingConstants.CENTER);

        summaryPanel.add(createSummaryCard("Total Users", adminUserCountLabel, COLOR_SUMMARY_CARD_BG));
        summaryPanel.add(createSummaryCard("Open Bugs", adminOpenBugCountLabel, COLOR_SUMMARY_CARD_BG));
        summaryPanel.add(createSummaryCard("Projects", adminProjectCountLabel, COLOR_SUMMARY_CARD_BG));
        contentContainer.add(summaryPanel, BorderLayout.CENTER);

        JPanel infoPanel = new JPanel();
        infoPanel.setLayout(new BoxLayout(infoPanel, BoxLayout.Y_AXIS));
        infoPanel.setOpaque(false);
        infoPanel.setBorder(new EmptyBorder(20, 30, 20, 30));

        JLabel infoTitle = new JLabel("Quick Access");
        infoTitle.setFont(FONT_TITLE.deriveFont(Font.PLAIN, 20f));
        infoTitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        JButton userMgmtButton = new JButton("Manage Users");
        JButton assignBugButton = new JButton("Assign Bugs");
        styleButton(userMgmtButton, COLOR_INFO, COLOR_BUTTON_TEXT_LIGHT);
        styleButton(assignBugButton, COLOR_WARNING, COLOR_BUTTON_TEXT_DARK);
        userMgmtButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        assignBugButton.setAlignmentX(Component.CENTER_ALIGNMENT);

        userMgmtButton.addActionListener(e -> appCardLayout.show(roleSpecificContentPanel, ADMIN_USER_MGMT));
        assignBugButton.addActionListener(e -> appCardLayout.show(roleSpecificContentPanel, ADMIN_BUG_ASSIGN));

        infoPanel.add(infoTitle);
        infoPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        infoPanel.add(userMgmtButton);
        infoPanel.add(Box.createRigidArea(new Dimension(0, 10)));
        infoPanel.add(assignBugButton);
        contentContainer.add(infoPanel, BorderLayout.SOUTH);

        Runnable refreshAdminDashboard = () -> {
            adminUserCountLabel.setText(String.valueOf(tracker.countUsers()));
            adminOpenBugCountLabel.setText(String.valueOf(tracker.countOpenBugs()));
            adminProjectCountLabel.setText(String.valueOf(tracker.countProjects()));
        };

        JPanel basePanel = (JPanel) contentContainer.getParent();
        basePanel.addAncestorListener(new javax.swing.event.AncestorListener() {
            public void ancestorAdded(javax.swing.event.AncestorEvent event) { refreshAdminDashboard.run(); }
            public void ancestorRemoved(javax.swing.event.AncestorEvent event) {}
            public void ancestorMoved(javax.swing.event.AncestorEvent event) {}
        });
        refreshAdminDashboard.run();
        return basePanel;
    }

    private JPanel createAdminUserManagementPanel() {
        JPanel contentContainer = createDashboardBasePanel("User Management", ADMIN_DASHBOARD);

        String[] userColumns = {"ID", "Username", "First Name", "Last Name", "Email", "Role"};
        DefaultTableModel userTableModel = new DefaultTableModel(userColumns, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        JTable userTable = new JTable(userTableModel);
        configureTableStyle(userTable);
        TableColumnResizer.setFixedColumnWidth(userTable, 0, 50);
        TableColumnResizer.setFixedColumnWidth(userTable, 5, 120);
        TableColumnResizer.adjustColumnPreferredWidths(userTable);

        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(userTableModel);
        userTable.setRowSorter(sorter);
        JScrollPane userTableScrollPane = new JScrollPane(userTable);
        userTableScrollPane.getViewport().setBackground(COLOR_LIGHT);
        contentContainer.add(userTableScrollPane, BorderLayout.CENTER);

        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setOpaque(false);
        formPanel.setBorder(new EmptyBorder(10, 0, 10, 0));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5); gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField userIdField = new JTextField(5); userIdField.setEditable(false); userIdField.setBackground(COLOR_NAV_BG);
        JTextField usernameField = new JTextField(15);
        JTextField firstNameField = new JTextField(15);
        JTextField lastNameField = new JTextField(15);
        JTextField emailField = new JTextField(20);
        JComboBox<String> roleCombo = new JComboBox<>(new String[]{"Admin", "Developer", "Tester", "ProjectManager"});

        int y = 0;
        gbc.gridx = 0; gbc.gridy = y; gbc.fill = GridBagConstraints.NONE; formPanel.add(new JLabel("User ID:"), gbc);
        gbc.gridx = 1; gbc.gridy = y++; gbc.fill = GridBagConstraints.HORIZONTAL; formPanel.add(userIdField, gbc);
        gbc.gridx = 0; gbc.gridy = y; gbc.fill = GridBagConstraints.NONE; formPanel.add(new JLabel("Username*:"), gbc);
        gbc.gridx = 1; gbc.gridy = y++; gbc.fill = GridBagConstraints.HORIZONTAL; formPanel.add(usernameField, gbc);
        gbc.gridx = 0; gbc.gridy = y; gbc.fill = GridBagConstraints.NONE; formPanel.add(new JLabel("First Name*:"), gbc);
        gbc.gridx = 1; gbc.gridy = y++; gbc.fill = GridBagConstraints.HORIZONTAL; formPanel.add(firstNameField, gbc);
        gbc.gridx = 0; gbc.gridy = y; gbc.fill = GridBagConstraints.NONE; formPanel.add(new JLabel("Last Name*:"), gbc);
        gbc.gridx = 1; gbc.gridy = y++; gbc.fill = GridBagConstraints.HORIZONTAL; formPanel.add(lastNameField, gbc);
        gbc.gridx = 0; gbc.gridy = y; gbc.fill = GridBagConstraints.NONE; formPanel.add(new JLabel("Email*:"), gbc);
        gbc.gridx = 1; gbc.gridy = y++; gbc.fill = GridBagConstraints.HORIZONTAL; formPanel.add(emailField, gbc);
        gbc.gridx = 0; gbc.gridy = y; gbc.fill = GridBagConstraints.NONE; formPanel.add(new JLabel("Role*:"), gbc);
        gbc.gridx = 1; gbc.gridy = y++; gbc.fill = GridBagConstraints.HORIZONTAL; formPanel.add(roleCombo, gbc);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 5));
        buttonPanel.setOpaque(false);
        JButton addButton = new JButton("Add New"); JButton updateButton = new JButton("Update Selected");
        JButton deleteButton = new JButton("Delete Selected"); JButton clearButton = new JButton("Clear Form");
        styleButton(addButton, COLOR_SUCCESS, COLOR_BUTTON_TEXT_LIGHT);
        styleButton(updateButton, COLOR_WARNING, COLOR_BUTTON_TEXT_DARK);
        styleButton(deleteButton, COLOR_DANGER, COLOR_BUTTON_TEXT_LIGHT);
        styleButton(clearButton, COLOR_SECONDARY, COLOR_BUTTON_TEXT_LIGHT);
        buttonPanel.add(addButton); buttonPanel.add(updateButton); buttonPanel.add(deleteButton); buttonPanel.add(clearButton);

        gbc.gridx = 0; gbc.gridy = y; gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER; gbc.insets = new Insets(15, 5, 5, 5);
        gbc.fill = GridBagConstraints.NONE;
        formPanel.add(buttonPanel, gbc);
        contentContainer.add(formPanel, BorderLayout.SOUTH);

        Runnable refreshUserTable = () -> {
            int selectedViewRow = userTable.getSelectedRow();
            int selectedUserId = -1;
            if (selectedViewRow != -1) {
                int modelRow = userTable.convertRowIndexToModel(selectedViewRow);
                if(modelRow != -1 && modelRow < userTableModel.getRowCount()){
                    try { selectedUserId = (int) userTableModel.getValueAt(modelRow, 0); }
                    catch (Exception ex) { System.err.println("Error getting selected User ID: " + ex.getMessage());}
                }
            }

            userTableModel.setRowCount(0);
            List<User> users = tracker.getAllUsers();
            if (users != null) users.forEach(user -> userTableModel.addRow(new Object[]{user.getUserId(), user.getUsername(), user.getFirstName(), user.getLastName(), user.getEmail(), user.getRole()}));

            final int finalSelectedUserId = selectedUserId;
            if (finalSelectedUserId != -1) {
                SwingUtilities.invokeLater(() -> {
                    for (int modelRow = 0; modelRow < userTableModel.getRowCount(); modelRow++) {
                        if (userTableModel.getValueAt(modelRow, 0) != null && userTableModel.getValueAt(modelRow, 0).equals(finalSelectedUserId)) {
                            int viewRow = userTable.convertRowIndexToView(modelRow);
                            if(viewRow != -1){
                                try {
                                    userTable.setRowSelectionInterval(viewRow, viewRow);
                                    userTable.scrollRectToVisible(userTable.getCellRect(viewRow, 0, true));
                                } catch (IllegalArgumentException iae){ userTable.clearSelection(); }
                            } else { userTable.clearSelection(); }
                            break;
                        }
                    }
                });
            } else {
                userTable.clearSelection();
            }
        };
        refreshUserTable.run();

        ActionListener clearUserFormAction = e -> {
            userTable.clearSelection();
            userIdField.setText("");
            usernameField.setText(""); usernameField.setEnabled(true);
            firstNameField.setText(""); lastNameField.setText("");
            emailField.setText(""); roleCombo.setSelectedIndex(0);
            usernameField.requestFocusInWindow();
        };
        clearButton.addActionListener(clearUserFormAction);

        addButton.addActionListener(e -> {
            String username = usernameField.getText().trim();
            String firstName = firstNameField.getText().trim();
            String lastName = lastNameField.getText().trim();
            String email = emailField.getText().trim();
            String role = (String) roleCombo.getSelectedItem();

            if (username.isEmpty() || firstName.isEmpty() || lastName.isEmpty() || email.isEmpty() || role == null) {
                JOptionPane.showMessageDialog(frame, "Username, First/Last Name, Email, and Role are required.", "Input Error", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (!email.contains("@") || !email.contains(".")) {
                JOptionPane.showMessageDialog(frame, "Invalid Email format.", "Input Error", JOptionPane.WARNING_MESSAGE); return;
            }

            JPasswordField pwd = new JPasswordField(15);
            JPasswordField confirmPwd = new JPasswordField(15);
            JPanel pwdPanel = new JPanel(new GridLayout(0, 2, 5, 5));
            pwdPanel.add(new JLabel("Enter Password*:")); pwdPanel.add(pwd);
            pwdPanel.add(new JLabel("Confirm Password*:")); pwdPanel.add(confirmPwd);
            int pwdResult = JOptionPane.showConfirmDialog(frame, pwdPanel, "Set Initial Password", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);

            if (pwdResult == JOptionPane.OK_OPTION) {
                String pass1 = new String(pwd.getPassword());
                String pass2 = new String(confirmPwd.getPassword());
                if (pass1.isEmpty() || pass1.length() < 6) {
                    JOptionPane.showMessageDialog(frame, "Password must be at least 6 characters.", "Password Error", JOptionPane.WARNING_MESSAGE); return;
                }
                if (!pass1.equals(pass2)) {
                    JOptionPane.showMessageDialog(frame, "Passwords do not match.", "Password Mismatch", JOptionPane.ERROR_MESSAGE); return;
                }

                User newUser = new User(username, firstName, lastName, email, pass1, role);
                if (tracker.addUser(newUser)) {
                    JOptionPane.showMessageDialog(frame, "User '" + username + "' added successfully.", "User Added", JOptionPane.INFORMATION_MESSAGE);
                    refreshUserTable.run();
                    clearUserFormAction.actionPerformed(null);
                } else {
                    JOptionPane.showMessageDialog(frame, "Failed to add user. Username '" + username + "' or Email might already exist.", "Error Adding User", JOptionPane.ERROR_MESSAGE);
                }
            }
        });

        updateButton.addActionListener(e -> {
            int selectedRow = userTable.getSelectedRow();
            if (selectedRow == -1) {
                JOptionPane.showMessageDialog(frame, "Please select a user to update.", "Selection Error", JOptionPane.WARNING_MESSAGE); return;
            }
            try {
                int userId = Integer.parseInt(userIdField.getText());
                String firstName = firstNameField.getText().trim();
                String lastName = lastNameField.getText().trim();
                String email = emailField.getText().trim();
                String role = (String) roleCombo.getSelectedItem();

                if (firstName.isEmpty() || lastName.isEmpty() || email.isEmpty() || role == null) {
                    JOptionPane.showMessageDialog(frame, "First/Last Name, Email, and Role cannot be empty.", "Input Error", JOptionPane.WARNING_MESSAGE); return;
                }
                if (!email.contains("@") || !email.contains(".")) {
                    JOptionPane.showMessageDialog(frame, "Invalid Email format.", "Input Error", JOptionPane.WARNING_MESSAGE); return;
                }

                User userToUpdate = tracker.getUser(userId);
                if(userToUpdate == null) {
                    JOptionPane.showMessageDialog(frame, "Cannot find user with ID " + userId, "Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }
                userToUpdate.setFirstName(firstName);
                userToUpdate.setLastName(lastName);
                userToUpdate.setEmail(email);
                userToUpdate.setRole(role);

                if (tracker.updateUser(userToUpdate)) {
                    JOptionPane.showMessageDialog(frame, "User '" + userToUpdate.getUsername() + "' updated successfully.", "User Updated", JOptionPane.INFORMATION_MESSAGE);
                    refreshUserTable.run();
                } else {
                    JOptionPane.showMessageDialog(frame, "Failed to update user. Email might conflict.", "Error Updating User", JOptionPane.ERROR_MESSAGE);
                }
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(frame, "Invalid User ID in form.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        deleteButton.addActionListener(e -> {
            int selectedRow = userTable.getSelectedRow();
            if (selectedRow == -1) {
                JOptionPane.showMessageDialog(frame, "Please select a user to delete.", "Selection Error", JOptionPane.WARNING_MESSAGE); return;
            }
            int modelRow = userTable.convertRowIndexToModel(selectedRow);
            int userId = (int) userTableModel.getValueAt(modelRow, 0);
            String usernameToDelete = (String) userTableModel.getValueAt(modelRow, 1);

            if (currentUser != null && currentUser.getUserId() == userId) {
                JOptionPane.showMessageDialog(frame, "You cannot delete your own account.", "Delete Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            int choice = JOptionPane.showConfirmDialog(frame,
                    "Are you sure you want to delete user '" + usernameToDelete + "' (ID: " + userId + ")?\n" +
                            "Bugs assigned to this user will be set to 'Unassigned'. This action cannot be undone.",
                    "Confirm Delete User", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (choice == JOptionPane.YES_OPTION) {
                if (tracker.deleteUser(userId)) {
                    JOptionPane.showMessageDialog(frame, "User '" + usernameToDelete + "' deleted successfully.", "User Deleted", JOptionPane.INFORMATION_MESSAGE);
                    refreshUserTable.run();
                    clearUserFormAction.actionPerformed(null);
                } else {
                    JOptionPane.showMessageDialog(frame, "Failed to delete user.", "Error Deleting User", JOptionPane.ERROR_MESSAGE);
                }
            }
        });

        userTable.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && userTable.getSelectedRow() != -1) {
                int selectedRow = userTable.getSelectedRow();
                int modelRow = userTable.convertRowIndexToModel(selectedRow);
                try {
                    userIdField.setText(userTableModel.getValueAt(modelRow, 0).toString());
                    usernameField.setText(userTableModel.getValueAt(modelRow, 1).toString());
                    usernameField.setEnabled(false);
                    firstNameField.setText(userTableModel.getValueAt(modelRow, 2).toString());
                    lastNameField.setText(userTableModel.getValueAt(modelRow, 3) != null ? userTableModel.getValueAt(modelRow, 3).toString() : "");
                    emailField.setText(userTableModel.getValueAt(modelRow, 4).toString());
                    selectComboBoxItem(roleCombo, userTableModel.getValueAt(modelRow, 5).toString());
                } catch (Exception ex){
                    clearUserFormAction.actionPerformed(null);
                }
            } else if (userTable.getSelectedRow() == -1) {
                clearUserFormAction.actionPerformed(null);
            }
        });

        JPanel basePanel = (JPanel) contentContainer.getParent();
        basePanel.addAncestorListener(new javax.swing.event.AncestorListener() {
            public void ancestorAdded(javax.swing.event.AncestorEvent event) { refreshUserTable.run(); }
            public void ancestorRemoved(javax.swing.event.AncestorEvent event) {}
            public void ancestorMoved(javax.swing.event.AncestorEvent event) {}
        });
        return basePanel;
    }

    private JPanel createAdminBugAssignmentPanel() {
        JPanel contentContainer = createDashboardBasePanel("Bug Assignment", ADMIN_DASHBOARD);

        JPanel filterPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        filterPanel.setOpaque(false); filterPanel.setBorder(new EmptyBorder(5,0,5,0));
        JComboBox<String> statusFilterCombo = new JComboBox<>(new String[]{"All Assignable (New/Reopened)", "NEW", "REOPENED", "ASSIGNED", "All Statuses"});
        JComboBox<Project> projectFilterCombo = new JComboBox<>();
        JButton filterButton = new JButton("Filter Bugs"); styleButton(filterButton, COLOR_INFO, COLOR_BUTTON_TEXT_LIGHT);

        projectFilterCombo.addItem(new Project(-1, "All Projects", ""));
        tracker.getAllProjects().forEach(projectFilterCombo::addItem);

        filterPanel.add(new JLabel("Status:")); filterPanel.add(statusFilterCombo);
        filterPanel.add(Box.createHorizontalStrut(15));
        filterPanel.add(new JLabel("Project:")); filterPanel.add(projectFilterCombo);
        filterPanel.add(Box.createHorizontalStrut(15));
        filterPanel.add(filterButton);
        contentContainer.add(filterPanel, BorderLayout.NORTH);

        String[] bugColumns = {"ID", "Title", "Status", "Priority", "Project", "Assignee", "Reporter"};
        DefaultTableModel bugTableModel = new DefaultTableModel(bugColumns, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        JTable bugTable = new JTable(bugTableModel);
        configureTableStyle(bugTable);
        TableColumnResizer.setFixedColumnWidth(bugTable, 0, 50);
        TableColumnResizer.setFixedColumnWidth(bugTable, 2, 110);
        TableColumnResizer.setFixedColumnWidth(bugTable, 3, 90);
        TableColumnResizer.adjustColumnPreferredWidths(bugTable);

        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(bugTableModel);
        bugTable.setRowSorter(sorter);
        JScrollPane bugTableScrollPane = new JScrollPane(bugTable);
        bugTableScrollPane.getViewport().setBackground(COLOR_LIGHT);
        contentContainer.add(bugTableScrollPane, BorderLayout.CENTER);

        JPanel assignmentPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
        assignmentPanel.setOpaque(false);
        assignmentPanel.setBorder(BorderFactory.createTitledBorder("Assign Selected Bug To:"));
        JComboBox<User> developerCombo = new JComboBox<>();
        developerCombo.addItem(new User("Unassigned", "", "", "", "", ""));
        tracker.getUsersByRole("Developer").forEach(developerCombo::addItem);

        JButton assignButton = new JButton("Assign / Unassign"); styleButton(assignButton, COLOR_PRIMARY, COLOR_BUTTON_TEXT_LIGHT);
        assignButton.setEnabled(false);

        assignmentPanel.add(new JLabel("Developer:")); assignmentPanel.add(developerCombo);
        assignmentPanel.add(assignButton);
        contentContainer.add(assignmentPanel, BorderLayout.SOUTH);

        Runnable refreshBugAssignTable = () -> {
            int selectedViewRow = bugTable.getSelectedRow();
            int selectedBugId = -1;
            if (selectedViewRow != -1) {
                int modelRow = bugTable.convertRowIndexToModel(selectedViewRow);
                if(modelRow != -1 && modelRow < bugTableModel.getRowCount()){
                    try {selectedBugId = (int) bugTableModel.getValueAt(modelRow, 0); }
                    catch (Exception ex) { /* ignore */ }
                }
            }

            bugTableModel.setRowCount(0);
            String selectedStatusFilter = (String) statusFilterCombo.getSelectedItem();
            Project selectedProject = (Project) projectFilterCombo.getSelectedItem();
            int projectIdFilter = (selectedProject != null) ? selectedProject.getProjectId() : -1;

            List<Bug> bugs = tracker.getAllBugs();
            List<Bug> filteredBugs = bugs.stream()
                    .filter(bug -> projectIdFilter == -1 || bug.getProjectId() == projectIdFilter)
                    .filter(bug -> {
                        String status = bug.getStatus();
                        switch (selectedStatusFilter) {
                            case "All Assignable (New/Reopened)": return "NEW".equalsIgnoreCase(status) || "REOPENED".equalsIgnoreCase(status);
                            case "All Statuses": return true;
                            default: return selectedStatusFilter.equalsIgnoreCase(status);
                        }
                    }).collect(Collectors.toList());

            filteredBugs.forEach(bug -> {
                Project project = tracker.getProject(bug.getProjectId());
                String projectName = (project != null) ? project.getProjectName() : "N/A";
                bugTableModel.addRow(new Object[]{
                        bug.getId(), bug.getTitle(), bug.getStatus(), bug.getPriority(),
                        projectName, bug.getAssigneeUsername(),
                        bug.getreporter_username()
                });
            });

            final int finalSelectedBugId = selectedBugId;
            if (finalSelectedBugId != -1) {
                SwingUtilities.invokeLater(() -> {
                    for (int modelRow = 0; modelRow < bugTableModel.getRowCount(); modelRow++) {
                        if (bugTableModel.getValueAt(modelRow, 0) != null && bugTableModel.getValueAt(modelRow, 0).equals(finalSelectedBugId)) {
                            int viewRow = bugTable.convertRowIndexToView(modelRow);
                            if(viewRow != -1){
                                try {
                                    bugTable.setRowSelectionInterval(viewRow, viewRow);
                                    bugTable.scrollRectToVisible(bugTable.getCellRect(viewRow, 0, true));
                                } catch (IllegalArgumentException iae){ bugTable.clearSelection(); }
                            } else { bugTable.clearSelection(); }
                            break;
                        }
                    }
                });
            } else {
                bugTable.clearSelection();
                assignButton.setEnabled(false);
            }
        };

        filterButton.addActionListener(e -> refreshBugAssignTable.run());
        refreshBugAssignTable.run();

        bugTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                assignButton.setEnabled(bugTable.getSelectedRow() != -1);
            }
        });

        assignButton.addActionListener(e -> {
            int selectedRow = bugTable.getSelectedRow();
            if (selectedRow == -1) {
                JOptionPane.showMessageDialog(frame, "Please select a bug.", "Selection Error", JOptionPane.WARNING_MESSAGE); return;
            }
            User selectedDeveloper = (User) developerCombo.getSelectedItem();
            if (selectedDeveloper == null) {
                JOptionPane.showMessageDialog(frame, "Please select a developer or 'Unassigned'.", "Selection Error", JOptionPane.WARNING_MESSAGE); return;
            }

            int modelRow = bugTable.convertRowIndexToModel(selectedRow);
            int bugId = (int) bugTableModel.getValueAt(modelRow, 0);
            String bugTitle = (String) bugTableModel.getValueAt(modelRow, 1);

            if (tracker.assignBug(bugId, selectedDeveloper.getUsername())) {
                JOptionPane.showMessageDialog(frame,
                        "Bug #" + bugId + " ('" + bugTitle + "') " +
                                ("Unassigned".equals(selectedDeveloper.getUsername()) ? "unassigned" : "assigned to " + selectedDeveloper.getName()),
                        "Assignment Success", JOptionPane.INFORMATION_MESSAGE);
                refreshBugAssignTable.run();
            } else {
                JOptionPane.showMessageDialog(frame, "Failed to assign bug #" + bugId, "Assignment Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        JPanel basePanel = (JPanel) contentContainer.getParent();
        basePanel.addAncestorListener(new javax.swing.event.AncestorListener() {
            public void ancestorAdded(javax.swing.event.AncestorEvent event) {
                User selectedDev = (User) developerCombo.getSelectedItem();
                developerCombo.removeAllItems();
                developerCombo.addItem(new User("Unassigned", "", "", "", "", ""));
                tracker.getUsersByRole("Developer").forEach(developerCombo::addItem);
                selectComboBoxItem(developerCombo, selectedDev);

                Project selectedProj = (Project) projectFilterCombo.getSelectedItem();
                projectFilterCombo.removeAllItems();
                projectFilterCombo.addItem(new Project(-1, "All Projects", ""));
                tracker.getAllProjects().forEach(projectFilterCombo::addItem);
                selectComboBoxItem(projectFilterCombo,selectedProj);

                refreshBugAssignTable.run();
            }
            public void ancestorRemoved(javax.swing.event.AncestorEvent event) {}
            public void ancestorMoved(javax.swing.event.AncestorEvent event) {}
        });
        return basePanel;
    }

    private JPanel createDeveloperDashboardPanel() {
        JPanel contentContainer = createDashboardBasePanel("Developer Dashboard", null);

        JPanel summaryPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 10));
        summaryPanel.setOpaque(false);
        devAssignedCountLabel = new JLabel("0", SwingConstants.CENTER);
        devInProgressCountLabel = new JLabel("0", SwingConstants.CENTER);
        devResolvedCountLabel = new JLabel("0", SwingConstants.CENTER);
        summaryPanel.add(createSummaryCard("Assigned To Me", devAssignedCountLabel, COLOR_SUMMARY_CARD_BG));
        summaryPanel.add(createSummaryCard("In Progress", devInProgressCountLabel, COLOR_SUMMARY_CARD_BG));
        summaryPanel.add(createSummaryCard("Resolved By Me", devResolvedCountLabel, COLOR_SUMMARY_CARD_BG));
        contentContainer.add(summaryPanel, BorderLayout.CENTER);

        JPanel infoPanel = new JPanel();
        infoPanel.setLayout(new BoxLayout(infoPanel, BoxLayout.Y_AXIS));
        infoPanel.setOpaque(false);
        infoPanel.setBorder(new EmptyBorder(20, 30, 20, 30));
        JLabel infoTitle = new JLabel("My Workflow");
        infoTitle.setFont(FONT_TITLE.deriveFont(Font.PLAIN, 20f));
        infoTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        JButton myBugsButton = new JButton("View My Bugs List");
        styleButton(myBugsButton, COLOR_INFO, COLOR_BUTTON_TEXT_LIGHT);
        myBugsButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        myBugsButton.addActionListener(e -> appCardLayout.show(roleSpecificContentPanel, DEV_MY_BUGS));
        infoPanel.add(infoTitle);
        infoPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        infoPanel.add(myBugsButton);
        contentContainer.add(infoPanel, BorderLayout.SOUTH);

        Runnable refreshDevDashboard = () -> {
            if (currentUser == null) return;
            String username = currentUser.getUsername();
            devAssignedCountLabel.setText(String.valueOf(tracker.countBugsByAssigneeAndStatus(username, "ASSIGNED")));
            devInProgressCountLabel.setText(String.valueOf(tracker.countBugsByAssigneeAndStatus(username, "IN_PROGRESS")));
            devResolvedCountLabel.setText(String.valueOf(tracker.countBugsByAssigneeAndStatus(username, "RESOLVED")));
        };

        JPanel basePanel = (JPanel) contentContainer.getParent();
        basePanel.addAncestorListener(new javax.swing.event.AncestorListener() {
            public void ancestorAdded(javax.swing.event.AncestorEvent event) { refreshDevDashboard.run(); }
            public void ancestorRemoved(javax.swing.event.AncestorEvent event) {}
            public void ancestorMoved(javax.swing.event.AncestorEvent event) {}
        });
        refreshDevDashboard.run();
        return basePanel;
    }

    private JPanel createDeveloperMyBugsPanel() {
        JPanel contentContainer = createDashboardBasePanel("My Assigned Bugs List", DEV_DASHBOARD);

        String[] bugColumns = {"ID", "Title", "Status", "Priority", "Project", "Reporter"};
        DefaultTableModel bugTableModel = new DefaultTableModel(bugColumns, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        JTable bugTable = new JTable(bugTableModel);
        configureTableStyle(bugTable);
        TableColumnResizer.setFixedColumnWidth(bugTable, 0, 50);
        TableColumnResizer.setFixedColumnWidth(bugTable, 2, 110);
        TableColumnResizer.setFixedColumnWidth(bugTable, 3, 90);
        TableColumnResizer.adjustColumnPreferredWidths(bugTable);

        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(bugTableModel);
        bugTable.setRowSorter(sorter);
        JScrollPane bugTableScrollPane = new JScrollPane(bugTable);
        bugTableScrollPane.getViewport().setBackground(COLOR_LIGHT);
        contentContainer.add(bugTableScrollPane, BorderLayout.CENTER);

        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 5));
        actionPanel.setOpaque(false);
        JComboBox<String> statusUpdateCombo = new JComboBox<>(new String[]{"Select New Status...", "IN_PROGRESS", "UNDER_REVIEW", "RESOLVED"});
        JButton updateStatusButton = new JButton("Update Status");
        JButton viewDetailsButton = new JButton("View/Edit Details");
        styleButton(updateStatusButton, COLOR_PRIMARY, COLOR_BUTTON_TEXT_LIGHT);
        styleButton(viewDetailsButton, COLOR_SECONDARY, COLOR_BUTTON_TEXT_LIGHT);
        updateStatusButton.setEnabled(false); viewDetailsButton.setEnabled(false);

        actionPanel.add(new JLabel("Set Status:"));
        actionPanel.add(statusUpdateCombo);
        actionPanel.add(updateStatusButton);
        actionPanel.add(viewDetailsButton);
        contentContainer.add(actionPanel, BorderLayout.SOUTH);

        Runnable refreshDevBugsTable = () -> {
            int selectedViewRow = bugTable.getSelectedRow();
            int selectedBugId = -1;
            if (selectedViewRow != -1) {
                int modelRow = bugTable.convertRowIndexToModel(selectedViewRow);
                if(modelRow != -1 && modelRow < bugTableModel.getRowCount()){
                    try {selectedBugId = (int) bugTableModel.getValueAt(modelRow, 0); }
                    catch (Exception ex) {/* ignore */}
                }
            }

            bugTableModel.setRowCount(0);
            if (currentUser == null) return;
            List<Bug> myBugs = tracker.getBugsByAssignee(currentUser.getUsername());
            myBugs.forEach(bug -> {
                Project project = tracker.getProject(bug.getProjectId());
                String projectName = (project != null) ? project.getProjectName() : "N/A";
                bugTableModel.addRow(new Object[]{
                        bug.getId(), bug.getTitle(), bug.getStatus(), bug.getPriority(),
                        projectName, bug.getreporter_username()
                });
            });

            final int finalSelectedBugId = selectedBugId;
            if (finalSelectedBugId != -1) {
                SwingUtilities.invokeLater(() -> {
                    for (int modelRow = 0; modelRow < bugTableModel.getRowCount(); modelRow++) {
                        if (bugTableModel.getValueAt(modelRow, 0) != null && bugTableModel.getValueAt(modelRow, 0).equals(finalSelectedBugId)) {
                            int viewRowToReselect = bugTable.convertRowIndexToView(modelRow);
                            if (viewRowToReselect != -1) {
                                try {
                                    bugTable.setRowSelectionInterval(viewRowToReselect, viewRowToReselect);
                                    bugTable.scrollRectToVisible(bugTable.getCellRect(viewRowToReselect, 0, true));
                                } catch (IllegalArgumentException iae) { bugTable.clearSelection(); }
                            } else { bugTable.clearSelection(); }
                            break;
                        }
                    }
                });
            } else {
                bugTable.clearSelection();
                statusUpdateCombo.setSelectedIndex(0);
                updateStatusButton.setEnabled(false);
                viewDetailsButton.setEnabled(false);
            }
        };
        refreshDevBugsTable.run();

        bugTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                boolean selected = bugTable.getSelectedRow() != -1;
                updateStatusButton.setEnabled(selected);
                viewDetailsButton.setEnabled(selected);
                if (!selected) { statusUpdateCombo.setSelectedIndex(0); }
            }
        });

        updateStatusButton.addActionListener(e -> {
            int selectedRow = bugTable.getSelectedRow();
            if (selectedRow == -1) {
                JOptionPane.showMessageDialog(frame, "Please select a bug to update.", "Selection Error", JOptionPane.WARNING_MESSAGE);
                return;
            }
            String newStatus = (String) statusUpdateCombo.getSelectedItem();
            if (newStatus == null || "Select New Status...".equals(newStatus)) {
                JOptionPane.showMessageDialog(frame, "Please select a valid status.", "Input Error", JOptionPane.WARNING_MESSAGE);
                return;
            }
            int modelRow = bugTable.convertRowIndexToModel(selectedRow);
            int bugId = (int) bugTableModel.getValueAt(modelRow, 0);

            if (tracker.updateBugStatus(bugId, newStatus)) {
                JOptionPane.showMessageDialog(frame, "Bug #" + bugId + " status updated to " + newStatus + ".", "Status Updated", JOptionPane.INFORMATION_MESSAGE);
                refreshDevBugsTable.run(); // Refresh table to show updated status and resolved date potentially
            } else {
                JOptionPane.showMessageDialog(frame, "Failed to update status for bug #" + bugId + ".", "Update Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        viewDetailsButton.addActionListener(e -> {
            int selectedRow = bugTable.getSelectedRow();
            if (selectedRow == -1) {
                JOptionPane.showMessageDialog(frame, "Please select a bug to view/edit.", "Selection Error", JOptionPane.WARNING_MESSAGE);
                return;
            }
            int modelRow = bugTable.convertRowIndexToModel(selectedRow);
            int bugId = (int) bugTableModel.getValueAt(modelRow, 0);
            Bug bug = tracker.getBug(bugId);
            if (bug != null) {
                // Pass true for allowEditBasedOnRole as this is the developer's own bug list
                showBugDetailDialog(bug, true, refreshDevBugsTable);
            } else {
                JOptionPane.showMessageDialog(frame, "Could not find bug details for ID: " + bugId, "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        JPanel basePanel = (JPanel) contentContainer.getParent();
        basePanel.addAncestorListener(new javax.swing.event.AncestorListener() {
            public void ancestorAdded(javax.swing.event.AncestorEvent event) { refreshDevBugsTable.run(); }
            public void ancestorRemoved(javax.swing.event.AncestorEvent event) {}
            public void ancestorMoved(javax.swing.event.AncestorEvent event) {}
        });
        return basePanel;
    }

    private JPanel createTesterDashboardPanel() {
        JPanel contentContainer = createDashboardBasePanel("Tester Dashboard", null);

        JPanel summaryPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 10));
        summaryPanel.setOpaque(false);
        testerReportedCountLabel = new JLabel("0", SwingConstants.CENTER);
        testerOpenReportsCountLabel = new JLabel("0", SwingConstants.CENTER);
        summaryPanel.add(createSummaryCard("Bugs Reported By Me", testerReportedCountLabel, COLOR_SUMMARY_CARD_BG));
        summaryPanel.add(createSummaryCard("My Open Reports", testerOpenReportsCountLabel, COLOR_SUMMARY_CARD_BG));
        contentContainer.add(summaryPanel, BorderLayout.CENTER);

        JPanel infoPanel = new JPanel();
        infoPanel.setLayout(new BoxLayout(infoPanel, BoxLayout.Y_AXIS));
        infoPanel.setOpaque(false);
        infoPanel.setBorder(new EmptyBorder(20, 30, 20, 30));
        JLabel infoTitle = new JLabel("Common Tasks");
        infoTitle.setFont(FONT_TITLE.deriveFont(Font.PLAIN, 20f));
        infoTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        JButton reportBugButton = new JButton("Report a New Bug");
        JButton myReportsButton = new JButton("View My Reported Bugs");
        JButton allBugsButton = new JButton("View All Bugs");
        styleButton(reportBugButton, COLOR_SUCCESS, COLOR_BUTTON_TEXT_LIGHT);
        styleButton(myReportsButton, COLOR_INFO, COLOR_BUTTON_TEXT_LIGHT);
        styleButton(allBugsButton, COLOR_SECONDARY, COLOR_BUTTON_TEXT_LIGHT);
        reportBugButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        myReportsButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        allBugsButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        reportBugButton.addActionListener(e -> appCardLayout.show(roleSpecificContentPanel, TESTER_REPORT_BUG));
        myReportsButton.addActionListener(e -> appCardLayout.show(roleSpecificContentPanel, TESTER_MY_REPORTS));
        allBugsButton.addActionListener(e -> appCardLayout.show(roleSpecificContentPanel, TESTER_ALL_BUGS));
        infoPanel.add(infoTitle);
        infoPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        infoPanel.add(reportBugButton);
        infoPanel.add(Box.createRigidArea(new Dimension(0, 10)));
        infoPanel.add(myReportsButton);
        infoPanel.add(Box.createRigidArea(new Dimension(0, 10)));
        infoPanel.add(allBugsButton);
        contentContainer.add(infoPanel, BorderLayout.SOUTH);

        Runnable refreshTesterDashboard = () -> {
            if (currentUser == null) return;
            String username = currentUser.getUsername();
            testerReportedCountLabel.setText(String.valueOf(tracker.getBugsByReporter(username).size()));
            testerOpenReportsCountLabel.setText(String.valueOf(tracker.countOpenBugsByReporter(username)));
        };
        JPanel basePanel = (JPanel) contentContainer.getParent();
        basePanel.addAncestorListener(new javax.swing.event.AncestorListener() {
            public void ancestorAdded(javax.swing.event.AncestorEvent event) { refreshTesterDashboard.run(); }
            public void ancestorRemoved(javax.swing.event.AncestorEvent event) {}
            public void ancestorMoved(javax.swing.event.AncestorEvent event) {}
        });
        refreshTesterDashboard.run();
        return basePanel;
    }

    private JPanel createTesterReportBugPanel() {
        JPanel contentContainer = createDashboardBasePanel("Report New Bug", TESTER_DASHBOARD);

        JPanel formContentPanel = new JPanel(new GridBagLayout());
        formContentPanel.setOpaque(false);
        formContentPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5); gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField titleField = new JTextField(35);
        JTextArea descriptionArea = new JTextArea(4, 35); descriptionArea.setLineWrap(true); descriptionArea.setWrapStyleWord(true);
        JScrollPane descriptionScroll = new JScrollPane(descriptionArea); descriptionScroll.setBorder(BorderFactory.createLineBorder(COLOR_BORDER));
        JComboBox<String> priorityCombo = new JComboBox<>(new String[]{"LOW", "MEDIUM", "HIGH", "CRITICAL"}); priorityCombo.setSelectedItem("MEDIUM");
        JComboBox<Project> projectCombo = new JComboBox<>();
        JTextArea stepsArea = new JTextArea(4, 35); stepsArea.setLineWrap(true); stepsArea.setWrapStyleWord(true);
        JScrollPane stepsScroll = new JScrollPane(stepsArea); stepsScroll.setBorder(BorderFactory.createLineBorder(COLOR_BORDER));
        JTextField environmentField = new JTextField(35);

        JComboBox<User> newBugAssigneeCombo = new JComboBox<>();
        JComboBox<String> newBugStatusCombo = new JComboBox<>(new String[]{"NEW", "ASSIGNED"}); // Tester usually reports as NEW or pre-assigns
        newBugStatusCombo.setSelectedItem("NEW");


        Runnable populateReportBugCombos = () -> {
            Project selectedProj = (Project) projectCombo.getSelectedItem();
            projectCombo.removeAllItems();
            List<Project> currentProjects = tracker.getAllProjects();
            if (currentProjects != null && !currentProjects.isEmpty()) {
                currentProjects.forEach(projectCombo::addItem);
                selectComboBoxItem(projectCombo, selectedProj);
                if(projectCombo.getSelectedIndex() == -1 && projectCombo.getItemCount() > 0) projectCombo.setSelectedIndex(0);
                projectCombo.setEnabled(true);
            } else {
                projectCombo.addItem(new Project(-1, "No Projects Available", "Contact Admin/PM to add projects."));
                projectCombo.setEnabled(false);
            }

            User selectedAssignee = (User) newBugAssigneeCombo.getSelectedItem();
            newBugAssigneeCombo.removeAllItems();
            newBugAssigneeCombo.addItem(new User("Unassigned", "", "", "", "", ""));
            tracker.getUsersByRole("Developer").forEach(newBugAssigneeCombo::addItem);
            selectComboBoxItem(newBugAssigneeCombo, selectedAssignee);
            if(newBugAssigneeCombo.getSelectedIndex() == -1) newBugAssigneeCombo.setSelectedIndex(0);
        };


        int y = 0;
        gbc.gridx = 0; gbc.gridy = y; gbc.anchor = GridBagConstraints.EAST; gbc.fill = GridBagConstraints.NONE; formContentPanel.add(new JLabel("Project*:"), gbc);
        gbc.gridx = 1; gbc.gridy = y++; gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0; formContentPanel.add(projectCombo, gbc); gbc.weightx = 0.0;
        gbc.gridx = 0; gbc.gridy = y; gbc.anchor = GridBagConstraints.EAST; gbc.fill = GridBagConstraints.NONE; formContentPanel.add(new JLabel("Title*:"), gbc);
        gbc.gridx = 1; gbc.gridy = y++; gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0; formContentPanel.add(titleField, gbc); gbc.weightx = 0.0;
        gbc.gridx = 0; gbc.gridy = y; gbc.anchor = GridBagConstraints.NORTHEAST; gbc.fill = GridBagConstraints.NONE; formContentPanel.add(new JLabel("Description*:"), gbc);
        gbc.gridx = 1; gbc.gridy = y++; gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.BOTH; gbc.weightx = 1.0; gbc.weighty = 0.3; formContentPanel.add(descriptionScroll, gbc); gbc.weightx = 0.0; gbc.weighty = 0.0;
        gbc.gridx = 0; gbc.gridy = y; gbc.anchor = GridBagConstraints.NORTHEAST; gbc.fill = GridBagConstraints.NONE; formContentPanel.add(new JLabel("Steps to Reproduce*:"), gbc);
        gbc.gridx = 1; gbc.gridy = y++; gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.BOTH; gbc.weightx = 1.0; gbc.weighty = 0.3; formContentPanel.add(stepsScroll, gbc); gbc.weightx = 0.0; gbc.weighty = 0.0;
        gbc.gridx = 0; gbc.gridy = y; gbc.anchor = GridBagConstraints.EAST; gbc.fill = GridBagConstraints.NONE; formContentPanel.add(new JLabel("Environment:"), gbc);
        gbc.gridx = 1; gbc.gridy = y++; gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0; formContentPanel.add(environmentField, gbc); gbc.weightx = 0.0;
        gbc.gridx = 0; gbc.gridy = y; gbc.anchor = GridBagConstraints.EAST; gbc.fill = GridBagConstraints.NONE; formContentPanel.add(new JLabel("Priority:"), gbc);
        gbc.gridx = 1; gbc.gridy = y++; gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.NONE; formContentPanel.add(priorityCombo, gbc);

        gbc.gridx = 0; gbc.gridy = y; gbc.anchor = GridBagConstraints.EAST; gbc.fill = GridBagConstraints.NONE; formContentPanel.add(new JLabel("Assignee:"), gbc);
        gbc.gridx = 1; gbc.gridy = y++; gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.HORIZONTAL; formContentPanel.add(newBugAssigneeCombo, gbc);
        gbc.gridx = 0; gbc.gridy = y; gbc.anchor = GridBagConstraints.EAST; gbc.fill = GridBagConstraints.NONE; formContentPanel.add(new JLabel("Status:"), gbc);
        gbc.gridx = 1; gbc.gridy = y++; gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.NONE; formContentPanel.add(newBugStatusCombo, gbc);


        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 5));
        buttonPanel.setOpaque(false);
        JButton submitButton = new JButton("Submit Bug Report");
        JButton clearButton = new JButton("Clear Form");
        styleButton(submitButton, COLOR_SUCCESS, COLOR_BUTTON_TEXT_LIGHT);
        styleButton(clearButton, COLOR_SECONDARY, COLOR_BUTTON_TEXT_LIGHT);
        buttonPanel.add(submitButton); buttonPanel.add(clearButton);

        contentContainer.add(formContentPanel, BorderLayout.CENTER);
        contentContainer.add(buttonPanel, BorderLayout.SOUTH);

        ActionListener clearReportForm = e -> {
            titleField.setText(""); descriptionArea.setText(""); stepsArea.setText(""); environmentField.setText("");
            priorityCombo.setSelectedItem("MEDIUM");
            newBugStatusCombo.setSelectedItem("NEW");
            if (newBugAssigneeCombo.getItemCount() > 0) newBugAssigneeCombo.setSelectedIndex(0);
            if (projectCombo.isEnabled() && projectCombo.getItemCount() > 0) {
                Object firstItem = projectCombo.getItemAt(0);
                if (firstItem instanceof Project && !("No Projects Available".equals(((Project)firstItem).getProjectName())) ) {
                    projectCombo.setSelectedIndex(0);
                }
            }
            titleField.requestFocusInWindow();
        };
        clearButton.addActionListener(clearReportForm);

        submitButton.addActionListener(e -> {
            if (!projectCombo.isEnabled() || projectCombo.getSelectedItem() == null) {
                JOptionPane.showMessageDialog(frame, "No project available or selected. Cannot report bug.", "Project Error", JOptionPane.WARNING_MESSAGE);
                return;
            }
            Project selectedProject = (Project) projectCombo.getSelectedItem();
            if (selectedProject == null || selectedProject.getProjectId() <= 0) {
                JOptionPane.showMessageDialog(frame, "Please select a valid Project.", "Invalid Project Selection", JOptionPane.WARNING_MESSAGE);
                return;
            }

            String title = titleField.getText().trim();
            String description = descriptionArea.getText().trim();
            String steps = stepsArea.getText().trim();
            String environment = environmentField.getText().trim();
            String priority = (String) priorityCombo.getSelectedItem();

            User selectedAssignee = (User) newBugAssigneeCombo.getSelectedItem();
            String assigneeUsernameForDb = (selectedAssignee != null && !"Unassigned".equals(selectedAssignee.getUsername())) ? selectedAssignee.getUsername() : null;

            String status = (String) newBugStatusCombo.getSelectedItem();
            // If assignee is chosen, status should be ASSIGNED, otherwise NEW.
            if (assigneeUsernameForDb != null && "NEW".equals(status)) {
                status = "ASSIGNED";
                selectComboBoxItem(newBugStatusCombo, "ASSIGNED"); // Reflect in UI
            } else if (assigneeUsernameForDb == null && "ASSIGNED".equals(status)) {
                status = "NEW"; // Should not happen if UI is synced, but defensive.
                selectComboBoxItem(newBugStatusCombo, "NEW");
            }


            if (title.isEmpty() || description.isEmpty() || steps.isEmpty()) {
                JOptionPane.showMessageDialog(frame, "Title, Description, and Steps to Reproduce are required.", "Incomplete Report", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (currentUser == null) {
                JOptionPane.showMessageDialog(frame, "Error: Cannot identify reporter. Please log in again.", "Internal Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            Bug newBug = tracker.createBug(title, description, priority, currentUser.getUsername(), selectedProject.getProjectId(),
                    steps, environment, assigneeUsernameForDb, status);

            if (newBug != null) {
                JOptionPane.showMessageDialog(frame, "Bug #" + newBug.getId() + " successfully reported for project '" + selectedProject.getProjectName() + "'.", "Bug Reported", JOptionPane.INFORMATION_MESSAGE);
                clearReportForm.actionPerformed(null);
            } else {
                JOptionPane.showMessageDialog(frame, "Failed to report bug. Please check console for errors or ensure assignee (if provided) is valid.", "Error Reporting Bug", JOptionPane.ERROR_MESSAGE);
            }
        });

        newBugAssigneeCombo.addActionListener(e -> {
            User selectedAssignee = (User) newBugAssigneeCombo.getSelectedItem();
            if (selectedAssignee != null && !"Unassigned".equals(selectedAssignee.getUsername())) {
                selectComboBoxItem(newBugStatusCombo, "ASSIGNED");
            } else {
                selectComboBoxItem(newBugStatusCombo, "NEW");
            }
        });


        JPanel basePanel = (JPanel) contentContainer.getParent();
        basePanel.addAncestorListener(new javax.swing.event.AncestorListener() {
            public void ancestorAdded(javax.swing.event.AncestorEvent event) {
                populateReportBugCombos.run();
                // After populating, ensure status combo reflects assignee state
                User selectedAssignee = (User) newBugAssigneeCombo.getSelectedItem();
                if (selectedAssignee != null && !"Unassigned".equals(selectedAssignee.getUsername())) {
                    selectComboBoxItem(newBugStatusCombo, "ASSIGNED");
                } else {
                    selectComboBoxItem(newBugStatusCombo, "NEW");
                }
            }
            public void ancestorRemoved(javax.swing.event.AncestorEvent event) {}
            public void ancestorMoved(javax.swing.event.AncestorEvent event) {}
        });
        populateReportBugCombos.run();
        return basePanel;
    }

    private JPanel createTesterMyReportsPanel() {
        JPanel contentContainer = createDashboardBasePanel("My Reported Bugs", TESTER_DASHBOARD);

        String[] bugColumns = {"ID", "Title", "Status", "Priority", "Project", "Assignee"};
        DefaultTableModel bugTableModel = new DefaultTableModel(bugColumns, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        JTable bugTable = new JTable(bugTableModel);
        configureTableStyle(bugTable);
        TableColumnResizer.setFixedColumnWidth(bugTable, 0, 50);
        TableColumnResizer.setFixedColumnWidth(bugTable, 2, 110);
        TableColumnResizer.setFixedColumnWidth(bugTable, 3, 90);
        TableColumnResizer.adjustColumnPreferredWidths(bugTable);

        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(bugTableModel);
        bugTable.setRowSorter(sorter);
        JScrollPane bugTableScrollPane = new JScrollPane(bugTable);
        bugTableScrollPane.getViewport().setBackground(COLOR_LIGHT);
        contentContainer.add(bugTableScrollPane, BorderLayout.CENTER);

        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 5)); actionPanel.setOpaque(false);
        JButton viewDetailsButton = new JButton("View Details"); JButton reopenButton = new JButton("Reopen Bug");
        styleButton(viewDetailsButton, COLOR_SECONDARY, COLOR_BUTTON_TEXT_LIGHT); styleButton(reopenButton, COLOR_WARNING, COLOR_BUTTON_TEXT_DARK);
        viewDetailsButton.setEnabled(false); reopenButton.setEnabled(false);

        actionPanel.add(reopenButton);
        actionPanel.add(viewDetailsButton);
        contentContainer.add(actionPanel, BorderLayout.SOUTH);

        Runnable refreshMyReportsTable = () -> {
            int selectedViewRow = bugTable.getSelectedRow();
            int selectedBugId = -1;
            if (selectedViewRow != -1) {
                int modelRow = bugTable.convertRowIndexToModel(selectedViewRow);
                if(modelRow != -1 && modelRow < bugTableModel.getRowCount()){
                    try { selectedBugId = (int) bugTableModel.getValueAt(modelRow, 0); }
                    catch (Exception ex) { /* ignore */}
                }
            }

            bugTableModel.setRowCount(0); if (currentUser == null) return;
            List<Bug> myBugs = tracker.getBugsByReporter(currentUser.getUsername());
            myBugs.forEach(bug -> {
                Project project = tracker.getProject(bug.getProjectId());
                String projectName = (project != null) ? project.getProjectName() : "N/A";
                bugTableModel.addRow(new Object[]{
                        bug.getId(), bug.getTitle(), bug.getStatus(), bug.getPriority(),
                        projectName, bug.getAssigneeUsername()
                });
            });

            final int finalSelectedBugId = selectedBugId;
            if (finalSelectedBugId != -1) {
                SwingUtilities.invokeLater(() -> {
                    for (int modelRow = 0; modelRow < bugTableModel.getRowCount(); modelRow++) {
                        if (bugTableModel.getValueAt(modelRow, 0) != null && bugTableModel.getValueAt(modelRow, 0).equals(finalSelectedBugId)) {
                            int viewRow = bugTable.convertRowIndexToView(modelRow);
                            if(viewRow != -1){
                                try {
                                    bugTable.setRowSelectionInterval(viewRow, viewRow);
                                    bugTable.scrollRectToVisible(bugTable.getCellRect(viewRow, 0, true));
                                } catch (IllegalArgumentException iae){ bugTable.clearSelection(); }
                            } else { bugTable.clearSelection(); }
                            break;
                        }
                    }
                });
            } else {
                bugTable.clearSelection();
                viewDetailsButton.setEnabled(false);
                reopenButton.setEnabled(false);
            }
        };
        refreshMyReportsTable.run();

        bugTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int selectedRow = bugTable.getSelectedRow();
                boolean selected = selectedRow != -1;
                viewDetailsButton.setEnabled(selected);
                if (selected) {
                    int modelRow = bugTable.convertRowIndexToModel(selectedRow);
                    if(modelRow >= 0 && modelRow < bugTableModel.getRowCount()){
                        Object statusObj = bugTableModel.getValueAt(modelRow, 2);
                        if(statusObj != null) {
                            String status = statusObj.toString();
                            reopenButton.setEnabled("RESOLVED".equalsIgnoreCase(status) || "CLOSED".equalsIgnoreCase(status));
                        } else { reopenButton.setEnabled(false); }
                    } else { reopenButton.setEnabled(false); }
                } else {
                    reopenButton.setEnabled(false);
                }
            }
        });

        reopenButton.addActionListener(e -> {
            int selectedRow = bugTable.getSelectedRow(); if (selectedRow == -1) return;
            int modelRow = bugTable.convertRowIndexToModel(selectedRow);
            if (modelRow < 0 || modelRow >= bugTableModel.getRowCount()) return;

            int bugId = (int) bugTableModel.getValueAt(modelRow, 0);
            String bugTitle = (String) bugTableModel.getValueAt(modelRow, 1);
            int choice = JOptionPane.showConfirmDialog(frame,
                    "Are you sure you want to reopen Bug #" + bugId + " ('" + bugTitle + "')?",
                    "Confirm Reopen", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (choice == JOptionPane.YES_OPTION) {
                if (tracker.updateBugStatus(bugId, "REOPENED")) {
                    JOptionPane.showMessageDialog(frame, "Bug #" + bugId + " reopened.", "Bug Reopened", JOptionPane.INFORMATION_MESSAGE);
                    refreshMyReportsTable.run();
                } else {
                    JOptionPane.showMessageDialog(frame, "Failed to reopen bug #" + bugId + ".", "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        });

        viewDetailsButton.addActionListener(e -> {
            int selectedRow = bugTable.getSelectedRow(); if (selectedRow == -1) return;
            int modelRow = bugTable.convertRowIndexToModel(selectedRow);
            if (modelRow < 0 || modelRow >= bugTableModel.getRowCount()) return;

            int bugId = (int) bugTableModel.getValueAt(modelRow, 0);
            Bug bug = tracker.getBug(bugId);
            if (bug != null) {
                showBugDetailDialog(bug, false, refreshMyReportsTable); // Testers usually don't edit much, but can view
            } else {
                JOptionPane.showMessageDialog(frame, "Could not find bug details for ID: " + bugId, "Error", JOptionPane.ERROR_MESSAGE);
            }
        });
        JPanel basePanel = (JPanel) contentContainer.getParent();
        basePanel.addAncestorListener(new javax.swing.event.AncestorListener() {
            public void ancestorAdded(javax.swing.event.AncestorEvent event) { refreshMyReportsTable.run(); }
            public void ancestorRemoved(javax.swing.event.AncestorEvent event) {}
            public void ancestorMoved(javax.swing.event.AncestorEvent event) {}
        });
        return basePanel;
    }

    private JPanel createTesterAllBugsPanel() {
        JPanel contentContainer = createDashboardBasePanel("All Bugs (Tester View)", TESTER_DASHBOARD);

        JPanel filterPanel = new JPanel(new FlowLayout(FlowLayout.LEFT)); filterPanel.setOpaque(false); filterPanel.setBorder(new EmptyBorder(5,0,5,0));
        JComboBox<String> statusFilterCombo = new JComboBox<>(new String[]{"All Statuses", "NEW", "ASSIGNED", "IN_PROGRESS", "UNDER_REVIEW", "RESOLVED", "CLOSED", "REOPENED"});
        JComboBox<Project> projectFilterCombo = new JComboBox<>();
        JComboBox<String> priorityFilterCombo = new JComboBox<>(new String[]{"All Priorities", "CRITICAL", "HIGH", "MEDIUM", "LOW"});
        JButton filterButton = new JButton("Filter Bugs"); styleButton(filterButton, COLOR_INFO, COLOR_BUTTON_TEXT_LIGHT);

        projectFilterCombo.addItem(new Project(-1, "All Projects", "")); tracker.getAllProjects().forEach(projectFilterCombo::addItem);

        filterPanel.add(new JLabel("Status:")); filterPanel.add(statusFilterCombo); filterPanel.add(Box.createHorizontalStrut(10));
        filterPanel.add(new JLabel("Project:")); filterPanel.add(projectFilterCombo); filterPanel.add(Box.createHorizontalStrut(10));
        filterPanel.add(new JLabel("Priority:")); filterPanel.add(priorityFilterCombo); filterPanel.add(Box.createHorizontalStrut(15));
        filterPanel.add(filterButton);
        contentContainer.add(filterPanel, BorderLayout.NORTH);

        String[] bugColumns = {"ID", "Title", "Status", "Priority", "Project", "Assignee", "Reporter"};
        DefaultTableModel bugTableModel = new DefaultTableModel(bugColumns, 0) { @Override public boolean isCellEditable(int row, int column) { return false; } };
        JTable bugTable = new JTable(bugTableModel); configureTableStyle(bugTable);
        TableColumnResizer.setFixedColumnWidth(bugTable, 0, 50); TableColumnResizer.setFixedColumnWidth(bugTable, 2, 110); TableColumnResizer.setFixedColumnWidth(bugTable, 3, 90);
        TableColumnResizer.adjustColumnPreferredWidths(bugTable);
        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(bugTableModel); bugTable.setRowSorter(sorter);
        JScrollPane bugTableScrollPane = new JScrollPane(bugTable); bugTableScrollPane.getViewport().setBackground(COLOR_LIGHT);
        contentContainer.add(bugTableScrollPane, BorderLayout.CENTER);

        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT)); actionPanel.setOpaque(false);
        JButton viewDetailsButton = new JButton("View Details"); styleButton(viewDetailsButton, COLOR_SECONDARY, COLOR_BUTTON_TEXT_LIGHT); viewDetailsButton.setEnabled(false);
        actionPanel.add(viewDetailsButton);
        contentContainer.add(actionPanel, BorderLayout.SOUTH);

        Runnable refreshTesterAllBugsTable = () -> {
            int selectedViewRow = bugTable.getSelectedRow();
            int selectedBugId = -1;
            if (selectedViewRow != -1) {
                int modelRow = bugTable.convertRowIndexToModel(selectedViewRow);
                if(modelRow != -1 && modelRow < bugTableModel.getRowCount()){
                    try { selectedBugId = (int) bugTableModel.getValueAt(modelRow, 0); }
                    catch (Exception ex) { /* ignore */}
                }
            }

            bugTableModel.setRowCount(0);
            String selectedStatus = (String) statusFilterCombo.getSelectedItem();
            Project selectedProject = (Project) projectFilterCombo.getSelectedItem();
            String selectedPriority = (String) priorityFilterCombo.getSelectedItem();
            int projectIdFilter = (selectedProject != null) ? selectedProject.getProjectId() : -1;

            List<Bug> bugs = tracker.getAllBugs();
            List<Bug> filteredBugs = bugs.stream()
                    .filter(bug -> projectIdFilter == -1 || bug.getProjectId() == projectIdFilter)
                    .filter(bug -> "All Statuses".equals(selectedStatus) || bug.getStatus().equalsIgnoreCase(selectedStatus))
                    .filter(bug -> "All Priorities".equals(selectedPriority) || bug.getPriority().equalsIgnoreCase(selectedPriority))
                    .collect(Collectors.toList());

            filteredBugs.forEach(bug -> {
                Project project = tracker.getProject(bug.getProjectId());
                String projectName = (project != null) ? project.getProjectName() : "N/A";
                bugTableModel.addRow(new Object[]{
                        bug.getId(), bug.getTitle(), bug.getStatus(), bug.getPriority(),
                        projectName, bug.getAssigneeUsername(), bug.getreporter_username()
                });
            });

            final int finalSelectedBugId = selectedBugId;
            if (finalSelectedBugId != -1) {
                SwingUtilities.invokeLater(() -> {
                    for (int modelRow = 0; modelRow < bugTableModel.getRowCount(); modelRow++) {
                        if (bugTableModel.getValueAt(modelRow, 0) != null && bugTableModel.getValueAt(modelRow, 0).equals(finalSelectedBugId)) {
                            int viewRow = bugTable.convertRowIndexToView(modelRow);
                            if(viewRow != -1){
                                try {
                                    bugTable.setRowSelectionInterval(viewRow, viewRow);
                                    bugTable.scrollRectToVisible(bugTable.getCellRect(viewRow, 0, true));
                                } catch (IllegalArgumentException iae){ bugTable.clearSelection(); }
                            } else { bugTable.clearSelection(); }
                            break;
                        }
                    }
                });
            } else {
                bugTable.clearSelection();
                viewDetailsButton.setEnabled(false);
            }
        };

        filterButton.addActionListener(e -> refreshTesterAllBugsTable.run());
        refreshTesterAllBugsTable.run();

        bugTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                viewDetailsButton.setEnabled(bugTable.getSelectedRow() != -1);
            }
        });

        viewDetailsButton.addActionListener(e -> {
            int selectedRow = bugTable.getSelectedRow(); if (selectedRow == -1) return;
            int modelRow = bugTable.convertRowIndexToModel(selectedRow);
            if (modelRow < 0 || modelRow >= bugTableModel.getRowCount()) return;
            int bugId = (int) bugTableModel.getValueAt(modelRow, 0);
            Bug bug = tracker.getBug(bugId);
            if (bug != null) {
                showBugDetailDialog(bug, false, refreshTesterAllBugsTable); // Tester view is typically read-only for details
            } else {
                JOptionPane.showMessageDialog(frame, "Could not find bug details for ID: " + bugId, "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        JPanel basePanel = (JPanel) contentContainer.getParent();
        basePanel.addAncestorListener(new javax.swing.event.AncestorListener() {
            public void ancestorAdded(javax.swing.event.AncestorEvent event) {
                Project selProj = (Project) projectFilterCombo.getSelectedItem();
                projectFilterCombo.removeAllItems();
                projectFilterCombo.addItem(new Project(-1, "All Projects", ""));
                tracker.getAllProjects().forEach(projectFilterCombo::addItem);
                selectComboBoxItem(projectFilterCombo,selProj);
                refreshTesterAllBugsTable.run();
            }
            public void ancestorRemoved(javax.swing.event.AncestorEvent event) {}
            public void ancestorMoved(javax.swing.event.AncestorEvent event) {}
        });
        return basePanel;
    }

    private JPanel createProjectManagerDashboardPanel() {
        JPanel contentContainer = createDashboardBasePanel("Project Manager Dashboard", null);

        JPanel summaryPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 10));
        summaryPanel.setOpaque(false);
        pmProjectCountLabel = new JLabel("0", SwingConstants.CENTER);
        pmTotalBugsCountLabel = new JLabel("0", SwingConstants.CENTER);
        pmCriticalBugsCountLabel = new JLabel("0", SwingConstants.CENTER);
        summaryPanel.add(createSummaryCard("Total Projects", pmProjectCountLabel, COLOR_SUMMARY_CARD_BG));
        summaryPanel.add(createSummaryCard("Total Bugs", pmTotalBugsCountLabel, COLOR_SUMMARY_CARD_BG));
        summaryPanel.add(createSummaryCard("Critical Bugs", pmCriticalBugsCountLabel, COLOR_SUMMARY_CARD_BG));
        contentContainer.add(summaryPanel, BorderLayout.CENTER);

        JPanel infoPanel = new JPanel();
        infoPanel.setLayout(new BoxLayout(infoPanel, BoxLayout.Y_AXIS));
        infoPanel.setOpaque(false);
        infoPanel.setBorder(new EmptyBorder(20, 30, 20, 30));
        JLabel infoTitle = new JLabel("Management Areas");
        infoTitle.setFont(FONT_TITLE.deriveFont(Font.PLAIN, 20f));
        infoTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        JButton projectsButton = new JButton("View Project Overview");
        JButton trackingButton = new JButton("Track All Bugs");
        JButton reportsButton = new JButton("Generate Reports");
        styleButton(projectsButton, COLOR_INFO, COLOR_BUTTON_TEXT_LIGHT);
        styleButton(trackingButton, COLOR_PRIMARY, COLOR_BUTTON_TEXT_LIGHT);
        styleButton(reportsButton, COLOR_SUCCESS, COLOR_BUTTON_TEXT_LIGHT);
        projectsButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        trackingButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        reportsButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        projectsButton.addActionListener(e -> appCardLayout.show(roleSpecificContentPanel, PM_PROJECT_OVERVIEW));
        trackingButton.addActionListener(e -> appCardLayout.show(roleSpecificContentPanel, PM_BUG_TRACKING));
        reportsButton.addActionListener(e -> appCardLayout.show(roleSpecificContentPanel, PM_REPORTS));
        infoPanel.add(infoTitle);
        infoPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        infoPanel.add(projectsButton);
        infoPanel.add(Box.createRigidArea(new Dimension(0, 10)));
        infoPanel.add(trackingButton);
        infoPanel.add(Box.createRigidArea(new Dimension(0, 10)));
        infoPanel.add(reportsButton);
        contentContainer.add(infoPanel, BorderLayout.SOUTH);

        Runnable refreshPmDashboard = () -> {
            pmProjectCountLabel.setText(String.valueOf(tracker.countProjects()));
            pmTotalBugsCountLabel.setText(String.valueOf(tracker.getAllBugs().size()));
            pmCriticalBugsCountLabel.setText(String.valueOf(tracker.countBugsByPriority("CRITICAL")));
        };
        JPanel basePanel = (JPanel) contentContainer.getParent();
        basePanel.addAncestorListener(new javax.swing.event.AncestorListener() {
            public void ancestorAdded(javax.swing.event.AncestorEvent event) { refreshPmDashboard.run(); }
            public void ancestorRemoved(javax.swing.event.AncestorEvent event) {}
            public void ancestorMoved(javax.swing.event.AncestorEvent event) {}
        });
        refreshPmDashboard.run();
        return basePanel;
    }

    private JPanel createProjectManagerProjectOverviewPanel() {
        JPanel contentContainer = createDashboardBasePanel("Project Overview", PM_DASHBOARD);

        String[] projColumns = {"ID", "Project Name", "Description", "Open Bugs"};
        DefaultTableModel projTableModel = new DefaultTableModel(projColumns, 0) { @Override public boolean isCellEditable(int row, int column) { return false; } };
        JTable projTable = new JTable(projTableModel); configureTableStyle(projTable);
        TableColumnResizer.setFixedColumnWidth(projTable, 0, 50);
        TableColumnResizer.setFixedColumnWidth(projTable, 3, 90);
        TableColumnResizer.adjustColumnPreferredWidths(projTable);
        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(projTableModel); projTable.setRowSorter(sorter);
        JScrollPane projScrollPane = new JScrollPane(projTable); projScrollPane.getViewport().setBackground(COLOR_LIGHT);
        contentContainer.add(projScrollPane, BorderLayout.CENTER);

        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actionPanel.setOpaque(false);
        JButton addProjectButton = new JButton("Add New Project");
        styleButton(addProjectButton, COLOR_SUCCESS, COLOR_BUTTON_TEXT_LIGHT);
        actionPanel.add(addProjectButton);
        contentContainer.add(actionPanel, BorderLayout.SOUTH);

        Runnable refreshProjectTable = () -> {
            projTableModel.setRowCount(0);
            List<Project> projects = tracker.getAllProjects();
            projects.forEach(proj -> {
                long openBugs = tracker.getBugsByProjectId(proj.getProjectId()).stream()
                        .filter(b -> !"CLOSED".equalsIgnoreCase(b.getStatus()) && !"RESOLVED".equalsIgnoreCase(b.getStatus())).count();
                projTableModel.addRow(new Object[]{proj.getProjectId(), proj.getProjectName(), proj.getDescription(), openBugs});
            });
            projTable.clearSelection();
        };
        refreshProjectTable.run();

        addProjectButton.addActionListener(e -> {
            JTextField projectNameField = new JTextField(25);
            JTextArea projectDescArea = new JTextArea(4, 25);
            projectDescArea.setLineWrap(true); projectDescArea.setWrapStyleWord(true);
            JScrollPane descScroll = new JScrollPane(projectDescArea);

            JPanel addProjectPanel = new JPanel(new GridBagLayout());
            GridBagConstraints gbcDialog = new GridBagConstraints();
            gbcDialog.insets = new Insets(5,5,5,5); gbcDialog.anchor = GridBagConstraints.WEST;
            gbcDialog.gridx=0; gbcDialog.gridy=0; addProjectPanel.add(new JLabel("Project Name*:"), gbcDialog);
            gbcDialog.gridx=1; gbcDialog.gridy=0; gbcDialog.fill = GridBagConstraints.HORIZONTAL; addProjectPanel.add(projectNameField, gbcDialog);
            gbcDialog.gridx=0; gbcDialog.gridy=1; gbcDialog.fill = GridBagConstraints.NONE; addProjectPanel.add(new JLabel("Description:"), gbcDialog);
            gbcDialog.gridx=1; gbcDialog.gridy=1; gbcDialog.fill = GridBagConstraints.BOTH; gbcDialog.weightx=1.0; gbcDialog.weighty=1.0; addProjectPanel.add(descScroll, gbcDialog);

            int result = JOptionPane.showConfirmDialog(frame, addProjectPanel, "Add New Project", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (result == JOptionPane.OK_OPTION) {
                String name = projectNameField.getText().trim();
                String desc = projectDescArea.getText().trim();
                if (name.isEmpty()) {
                    JOptionPane.showMessageDialog(frame, "Project Name cannot be empty.", "Input Error", JOptionPane.WARNING_MESSAGE);
                    return;
                }
                if (currentUser == null) {
                    JOptionPane.showMessageDialog(frame, "Cannot identify project creator. Please log in again.", "Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }
                Project newProject = new Project(name, desc, currentUser.getUsername());
                if (tracker.addProject(newProject)) {
                    JOptionPane.showMessageDialog(frame, "Project '" + name + "' added successfully.", "Project Added", JOptionPane.INFORMATION_MESSAGE);
                    refreshProjectTable.run();
                } else {
                    JOptionPane.showMessageDialog(frame, "Failed to add project. Name might already exist.", "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        });

        JPanel basePanel = (JPanel) contentContainer.getParent();
        basePanel.addAncestorListener(new javax.swing.event.AncestorListener() {
            public void ancestorAdded(javax.swing.event.AncestorEvent event) { refreshProjectTable.run(); }
            public void ancestorRemoved(javax.swing.event.AncestorEvent event) {}
            public void ancestorMoved(javax.swing.event.AncestorEvent event) {}
        });
        return basePanel;
    }

    private JPanel createProjectManagerBugTrackingPanel() {
        JPanel contentContainer = createDashboardBasePanel("Bug Tracking (PM View)", PM_DASHBOARD);

        JPanel filterPanel = new JPanel(new FlowLayout(FlowLayout.LEFT)); filterPanel.setOpaque(false); filterPanel.setBorder(new EmptyBorder(5,0,5,0));
        JComboBox<String> statusFilterCombo = new JComboBox<>(new String[]{"All Statuses", "NEW", "ASSIGNED", "IN_PROGRESS", "UNDER_REVIEW", "RESOLVED", "CLOSED", "REOPENED"});
        JComboBox<Project> projectFilterCombo = new JComboBox<>();
        JComboBox<String> priorityFilterCombo = new JComboBox<>(new String[]{"All Priorities", "CRITICAL", "HIGH", "MEDIUM", "LOW"});
        JComboBox<User> assigneeFilterCombo = new JComboBox<>();
        JButton filterButton = new JButton("Filter Bugs"); styleButton(filterButton, COLOR_INFO, COLOR_BUTTON_TEXT_LIGHT);

        projectFilterCombo.addItem(new Project(-1, "All Projects", "")); tracker.getAllProjects().forEach(projectFilterCombo::addItem);
        assigneeFilterCombo.addItem(new User("All Assignees", "", "", "", "", ""));
        assigneeFilterCombo.addItem(new User("Unassigned", "", "", "", "", ""));
        tracker.getUsersByRole("Developer").forEach(assigneeFilterCombo::addItem);

        filterPanel.add(new JLabel("Status:")); filterPanel.add(statusFilterCombo); filterPanel.add(Box.createHorizontalStrut(10));
        filterPanel.add(new JLabel("Project:")); filterPanel.add(projectFilterCombo); filterPanel.add(Box.createHorizontalStrut(10));
        filterPanel.add(new JLabel("Priority:")); filterPanel.add(priorityFilterCombo); filterPanel.add(Box.createHorizontalStrut(10));
        filterPanel.add(new JLabel("Assignee:")); filterPanel.add(assigneeFilterCombo); filterPanel.add(Box.createHorizontalStrut(15));
        filterPanel.add(filterButton);
        contentContainer.add(filterPanel, BorderLayout.NORTH);

        String[] bugColumns = {"ID", "Title", "Status", "Priority", "Project", "Assignee", "Reporter"};
        DefaultTableModel bugTableModel = new DefaultTableModel(bugColumns, 0) { @Override public boolean isCellEditable(int row, int column) { return false; } };
        JTable bugTable = new JTable(bugTableModel); configureTableStyle(bugTable);
        TableColumnResizer.setFixedColumnWidth(bugTable, 0, 50); TableColumnResizer.setFixedColumnWidth(bugTable, 2, 110); TableColumnResizer.setFixedColumnWidth(bugTable, 3, 90);
        TableColumnResizer.adjustColumnPreferredWidths(bugTable);
        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(bugTableModel); bugTable.setRowSorter(sorter);
        JScrollPane bugTableScrollPane = new JScrollPane(bugTable); bugTableScrollPane.getViewport().setBackground(COLOR_LIGHT);
        contentContainer.add(bugTableScrollPane, BorderLayout.CENTER);

        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT)); actionPanel.setOpaque(false);
        JButton viewDetailsButton = new JButton("View/Edit Details"); styleButton(viewDetailsButton, COLOR_SECONDARY, COLOR_BUTTON_TEXT_LIGHT); viewDetailsButton.setEnabled(false);
        actionPanel.add(viewDetailsButton);
        contentContainer.add(actionPanel, BorderLayout.SOUTH);

        Runnable refreshPMBugTable = () -> {
            int selectedViewRow = bugTable.getSelectedRow();
            int selectedBugId = -1;
            if (selectedViewRow != -1) {
                int modelRow = bugTable.convertRowIndexToModel(selectedViewRow);
                if(modelRow != -1 && modelRow < bugTableModel.getRowCount()){
                    try {selectedBugId = (int) bugTableModel.getValueAt(modelRow, 0); }
                    catch (Exception ex) {/* ignore */}
                }
            }

            bugTableModel.setRowCount(0);
            String selectedStatus = (String) statusFilterCombo.getSelectedItem();
            Project selectedProject = (Project) projectFilterCombo.getSelectedItem();
            String selectedPriority = (String) priorityFilterCombo.getSelectedItem();
            User selectedAssigneeUser = (User) assigneeFilterCombo.getSelectedItem();
            int projectIdFilter = (selectedProject != null) ? selectedProject.getProjectId() : -1;

            String assigneeFilter = null;
            boolean filterForNullAssignee = false;

            if (selectedAssigneeUser != null && !"All Assignees".equals(selectedAssigneeUser.getUsername())) {
                if ("Unassigned".equals(selectedAssigneeUser.getUsername())) {
                    filterForNullAssignee = true;
                } else {
                    assigneeFilter = selectedAssigneeUser.getUsername();
                }
            }

            List<Bug> bugs = tracker.getAllBugs();
            final String finalAssigneeFilter = assigneeFilter;
            final boolean finalFilterForNullAssignee = filterForNullAssignee;

            List<Bug> filteredBugs = bugs.stream()
                    .filter(bug -> projectIdFilter == -1 || bug.getProjectId() == projectIdFilter)
                    .filter(bug -> "All Statuses".equals(selectedStatus) || bug.getStatus().equalsIgnoreCase(selectedStatus))
                    .filter(bug -> "All Priorities".equals(selectedPriority) || bug.getPriority().equalsIgnoreCase(selectedPriority))
                    .filter(bug -> {
                        if (finalAssigneeFilter == null && !finalFilterForNullAssignee) return true;
                        if (finalFilterForNullAssignee) return bug.getRawAssigneeUsername() == null;
                        return bug.getRawAssigneeUsername() != null && bug.getRawAssigneeUsername().equalsIgnoreCase(finalAssigneeFilter);
                    })
                    .collect(Collectors.toList());

            filteredBugs.forEach(bug -> {
                Project project = tracker.getProject(bug.getProjectId());
                String projectName = (project != null) ? project.getProjectName() : "N/A";
                bugTableModel.addRow(new Object[]{
                        bug.getId(), bug.getTitle(), bug.getStatus(), bug.getPriority(),
                        projectName, bug.getAssigneeUsername(), bug.getreporter_username()
                });
            });

            final int finalSelectedBugId = selectedBugId;
            if (finalSelectedBugId != -1) {
                SwingUtilities.invokeLater(() -> {
                    for (int modelRow = 0; modelRow < bugTableModel.getRowCount(); modelRow++) {
                        if (bugTableModel.getValueAt(modelRow, 0) != null && bugTableModel.getValueAt(modelRow, 0).equals(finalSelectedBugId)) {
                            int viewRow = bugTable.convertRowIndexToView(modelRow);
                            if(viewRow != -1){
                                try {
                                    bugTable.setRowSelectionInterval(viewRow, viewRow);
                                    bugTable.scrollRectToVisible(bugTable.getCellRect(viewRow, 0, true));
                                } catch (IllegalArgumentException iae){ bugTable.clearSelection(); }
                            } else { bugTable.clearSelection(); }
                            break;
                        }
                    }
                });
            } else {
                bugTable.clearSelection();
                viewDetailsButton.setEnabled(false);
            }
        };

        filterButton.addActionListener(e -> refreshPMBugTable.run());
        refreshPMBugTable.run();

        bugTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                viewDetailsButton.setEnabled(bugTable.getSelectedRow() != -1);
            }
        });

        viewDetailsButton.addActionListener(e -> {
            int selectedRow = bugTable.getSelectedRow(); if (selectedRow == -1) return;
            int modelRow = bugTable.convertRowIndexToModel(selectedRow);
            if (modelRow < 0 || modelRow >= bugTableModel.getRowCount()) return;
            int bugId = (int) bugTableModel.getValueAt(modelRow, 0);
            Bug bug = tracker.getBug(bugId);
            if (bug != null) {
                showBugDetailDialog(bug, true, refreshPMBugTable); // PM can edit details
            } else {
                JOptionPane.showMessageDialog(frame, "Could not find bug details for ID: " + bugId, "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        JPanel basePanel = (JPanel) contentContainer.getParent();
        basePanel.addAncestorListener(new javax.swing.event.AncestorListener() {
            public void ancestorAdded(javax.swing.event.AncestorEvent event) {
                Project selProj = (Project) projectFilterCombo.getSelectedItem();
                projectFilterCombo.removeAllItems();
                projectFilterCombo.addItem(new Project(-1, "All Projects", ""));
                tracker.getAllProjects().forEach(projectFilterCombo::addItem);
                selectComboBoxItem(projectFilterCombo,selProj);

                User selAssignee = (User) assigneeFilterCombo.getSelectedItem();
                assigneeFilterCombo.removeAllItems();
                assigneeFilterCombo.addItem(new User("All Assignees", "", "", "", "", ""));
                assigneeFilterCombo.addItem(new User("Unassigned", "", "", "", "", ""));
                tracker.getUsersByRole("Developer").forEach(assigneeFilterCombo::addItem);
                selectComboBoxItem(assigneeFilterCombo, selAssignee);

                refreshPMBugTable.run();
            }
            public void ancestorRemoved(javax.swing.event.AncestorEvent event) {}
            public void ancestorMoved(javax.swing.event.AncestorEvent event) {}
        });
        return basePanel;
    }

    private JPanel createProjectManagerReportsPanel() {
        JPanel contentContainer = createDashboardBasePanel("Generate Reports", PM_DASHBOARD);

        JPanel buttonContentPanel = new JPanel(new GridBagLayout());
        buttonContentPanel.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 20, 10, 20);
        gbc.anchor = GridBagConstraints.CENTER;

        JButton statusSummaryButton = new JButton("Generate Bug Status Summary");
        styleButton(statusSummaryButton, COLOR_INFO, COLOR_BUTTON_TEXT_LIGHT);
        gbc.gridy = 0; buttonContentPanel.add(statusSummaryButton, gbc);

        statusSummaryButton.addActionListener(e -> {
            String summary = tracker.generateBugStatusSummary();
            JTextArea summaryArea = new JTextArea(summary, 12, 45);
            summaryArea.setEditable(false);
            summaryArea.setFont(new Font("Monospaced", Font.PLAIN, 14));
            summaryArea.setLineWrap(false);
            summaryArea.setBackground(COLOR_LIGHT);
            JScrollPane scrollPane = new JScrollPane(summaryArea);
            scrollPane.setPreferredSize(new Dimension(500, 300));
            JOptionPane.showMessageDialog(frame, scrollPane, "Bug Status Summary Report", JOptionPane.INFORMATION_MESSAGE);
        });

        gbc.gridy = 1;
        JLabel futureLabel = new JLabel("(More report types like bugs per project, priority distribution, etc. can be added here)");
        futureLabel.setForeground(COLOR_SECONDARY);
        buttonContentPanel.add(futureLabel, gbc);

        contentContainer.add(buttonContentPanel, BorderLayout.CENTER);
        return (JPanel) contentContainer.getParent();
    }


    // --- Helper Methods ---
    private void configureTableStyle(JTable table) {
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.setFillsViewportHeight(true);
        table.setRowHeight(28);
        table.setGridColor(COLOR_BORDER);
        table.setShowGrid(true);

        table.getTableHeader().setFont(FONT_TABLE_HEADER);
        table.getTableHeader().setBackground(COLOR_NAV_BG.darker());
        table.getTableHeader().setForeground(COLOR_DARK);
        table.getTableHeader().setBorder(BorderFactory.createLineBorder(COLOR_BORDER));
        table.getTableHeader().setReorderingAllowed(false);

        table.setFont(FONT_TABLE_CELL);
        table.setIntercellSpacing(new Dimension(5, 2));
        table.setBackground(COLOR_LIGHT);
        table.setForeground(COLOR_DARK);

        table.setSelectionBackground(COLOR_PRIMARY);
        table.setSelectionForeground(COLOR_BUTTON_TEXT_LIGHT);

        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus,
                                                           int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                if (!isSelected) {
                    c.setBackground(row % 2 == 0 ? COLOR_LIGHT : new Color(238, 242, 245));
                }
                if (c instanceof JComponent) {
                    ((JComponent) c).setBorder(new EmptyBorder(2, 5, 2, 5));
                }
                return c;
            }
        });
    }

    private void selectComboBoxItem(JComboBox<?> comboBox, Object itemToSelect) {
        if (itemToSelect == null) {
            if (comboBox.getItemCount() > 0 && comboBox.getItemAt(0)!=null && "Unassigned".equals(comboBox.getItemAt(0).toString())) {
                comboBox.setSelectedIndex(0);
            } else if (comboBox.getItemCount() > 0 && comboBox.getItemAt(0)!=null && "All Assignees".equals(comboBox.getItemAt(0).toString())) {
                comboBox.setSelectedIndex(0);
            } else if (comboBox.getItemCount() > 0 && comboBox.getItemAt(0)!=null && "All Projects".equals(comboBox.getItemAt(0).toString())) {
                comboBox.setSelectedIndex(0);
            } else {
                comboBox.setSelectedIndex(-1);
            }
            return;
        }
        ComboBoxModel<?> model = comboBox.getModel();
        for (int i = 0; i < model.getSize(); i++) {
            if (model.getElementAt(i) != null && model.getElementAt(i).equals(itemToSelect)) {
                comboBox.setSelectedIndex(i);
                return;
            }
        }
        // Fallback: If exact object match fails, try matching by string representation (useful for status/priority)
        String itemString = itemToSelect.toString();
        for (int i = 0; i < model.getSize(); i++) {
            if (model.getElementAt(i) != null && model.getElementAt(i).toString().equalsIgnoreCase(itemString)) {
                comboBox.setSelectedIndex(i);
                return;
            }
        }
        // Final fallback: If nothing matches, try selecting the first 'special' item or -1
        if (comboBox.getItemCount() > 0 && comboBox.getItemAt(0)!=null && "Unassigned".equals(comboBox.getItemAt(0).toString())) {
            comboBox.setSelectedIndex(0);
        } else if (comboBox.getItemCount() > 0 && comboBox.getItemAt(0)!=null && "All Assignees".equals(comboBox.getItemAt(0).toString())) {
            comboBox.setSelectedIndex(0);
        } else if (comboBox.getItemCount() > 0 && comboBox.getItemAt(0)!=null && "All Projects".equals(comboBox.getItemAt(0).toString())) {
            comboBox.setSelectedIndex(0);
        } else {
            comboBox.setSelectedIndex(-1); // No match found
        }
    }


    private void showBugDetailDialog(Bug bug, boolean allowEditBasedOnRole, Runnable refreshCallback) {
        JDialog dialog = new JDialog(frame, "Bug Details (ID: " + bug.getId() + ")", true);
        dialog.setSize(750, 700); // Increased height slightly for resolved date
        dialog.setLocationRelativeTo(frame);
        dialog.setLayout(new BorderLayout(10, 10));
        dialog.getContentPane().setBackground(COLOR_PANEL_BACKGROUND);

        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBorder(new EmptyBorder(15, 15, 15, 15)); formPanel.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6); gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField titleField = new JTextField(bug.getTitle(), 40);
        JTextArea descriptionArea = new JTextArea(bug.getDescription(), 7, 40); descriptionArea.setLineWrap(true); descriptionArea.setWrapStyleWord(true);
        JScrollPane descriptionScroll = new JScrollPane(descriptionArea); descriptionScroll.setBorder(BorderFactory.createLineBorder(COLOR_BORDER));
        JTextArea stepsArea = new JTextArea(bug.getStepsToReproduce(), 7, 40); stepsArea.setLineWrap(true); stepsArea.setWrapStyleWord(true);
        JScrollPane stepsScroll = new JScrollPane(stepsArea); stepsScroll.setBorder(BorderFactory.createLineBorder(COLOR_BORDER));
        JTextField environmentField = new JTextField(bug.getEnvironment(), 40);

        JComboBox<String> priorityCombo = new JComboBox<>(new String[]{"LOW", "MEDIUM", "HIGH", "CRITICAL"}); selectComboBoxItem(priorityCombo, bug.getPriority());
        JComboBox<String> statusCombo = new JComboBox<>(new String[]{"NEW", "ASSIGNED", "IN_PROGRESS", "UNDER_REVIEW", "RESOLVED", "CLOSED", "REOPENED"}); selectComboBoxItem(statusCombo, bug.getStatus());

        JComboBox<Project> projectCombo = new JComboBox<>();
        Project currentProject = tracker.getProject(bug.getProjectId());
        tracker.getAllProjects().forEach(projectCombo::addItem);
        if (currentProject != null) { selectComboBoxItem(projectCombo, currentProject); }
        else if (projectCombo.getItemCount() > 0) { projectCombo.setSelectedIndex(0); }
        else {projectCombo.setSelectedIndex(-1);}

        JComboBox<User> assigneeCombo = new JComboBox<>();
        assigneeCombo.addItem(new User("Unassigned", "", "", "", "", ""));
        tracker.getUsersByRole("Developer").forEach(assigneeCombo::addItem);
        User currentAssignee = tracker.getUserByUsername(bug.getRawAssigneeUsername());
        if(currentAssignee != null) { selectComboBoxItem(assigneeCombo, currentAssignee); }
        else { selectComboBoxItem(assigneeCombo, assigneeCombo.getItemAt(0)); } // Default to "Unassigned"

        boolean canAdminOrPmEditAll = currentUser != null && ("Admin".equals(currentUser.getRole()) || "ProjectManager".equals(currentUser.getRole()));
        boolean canDeveloperEditOwn = allowEditBasedOnRole && currentUser != null && "Developer".equals(currentUser.getRole()) &&
                ( (bug.getRawAssigneeUsername() != null && bug.getRawAssigneeUsername().equals(currentUser.getUsername())) ||
                        (bug.getRawAssigneeUsername() == null && canAdminOrPmEditAll) ); // Dev can edit if unassigned AND they have rights of Admin/PM (edge case, usually Admin/PM handles unassigned)

        boolean isGenerallyEditable = canAdminOrPmEditAll || canDeveloperEditOwn;

        titleField.setEditable(isGenerallyEditable); titleField.setBackground(isGenerallyEditable ? Color.WHITE : COLOR_NAV_BG);
        descriptionArea.setEditable(isGenerallyEditable); descriptionArea.setBackground(isGenerallyEditable ? Color.WHITE : COLOR_NAV_BG);
        stepsArea.setEditable(isGenerallyEditable); stepsArea.setBackground(isGenerallyEditable ? Color.WHITE : COLOR_NAV_BG);
        environmentField.setEditable(isGenerallyEditable); environmentField.setBackground(isGenerallyEditable ? Color.WHITE : COLOR_NAV_BG);
        priorityCombo.setEnabled(isGenerallyEditable);
        statusCombo.setEnabled(isGenerallyEditable); // Developer can change status of their own bugs

        projectCombo.setEnabled(canAdminOrPmEditAll); // Only Admin/PM can change project association
        assigneeCombo.setEnabled(canAdminOrPmEditAll || (canDeveloperEditOwn && bug.getRawAssigneeUsername() == null) ); // Admin/PM or Dev if bug is unassigned


        JTextField reporterField = new JTextField(bug.getreporter_username(), 20); reporterField.setEditable(false); reporterField.setBackground(COLOR_NAV_BG);
        JTextField createdDateField = new JTextField(bug.getFormattedCreatedDate(), 20); createdDateField.setEditable(false); createdDateField.setBackground(COLOR_NAV_BG);
        JTextField resolvedDateField = new JTextField(bug.getFormattedResolvedDate(), 20); resolvedDateField.setEditable(false); resolvedDateField.setBackground(COLOR_NAV_BG);


        int y = 0;
        gbc.gridx = 0; gbc.gridy = y; gbc.anchor = GridBagConstraints.EAST; gbc.fill = GridBagConstraints.NONE; formPanel.add(new JLabel("Title:"), gbc);
        gbc.gridx = 1; gbc.gridy = y++; gbc.gridwidth = 3; gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0; formPanel.add(titleField, gbc); gbc.weightx = 0.0; gbc.gridwidth = 1;
        gbc.gridx = 0; gbc.gridy = y; gbc.anchor = GridBagConstraints.NORTHEAST; gbc.fill = GridBagConstraints.NONE; formPanel.add(new JLabel("Description:"), gbc);
        gbc.gridx = 1; gbc.gridy = y++; gbc.gridwidth = 3; gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.BOTH; gbc.weightx = 1.0; gbc.weighty = 0.35; formPanel.add(descriptionScroll, gbc); gbc.weightx = 0.0; gbc.weighty = 0.0; gbc.gridwidth = 1;
        gbc.gridx = 0; gbc.gridy = y; gbc.anchor = GridBagConstraints.NORTHEAST; gbc.fill = GridBagConstraints.NONE; formPanel.add(new JLabel("Steps:"), gbc);
        gbc.gridx = 1; gbc.gridy = y++; gbc.gridwidth = 3; gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.BOTH; gbc.weightx = 1.0; gbc.weighty = 0.35; formPanel.add(stepsScroll, gbc); gbc.weightx = 0.0; gbc.weighty = 0.0; gbc.gridwidth = 1;
        gbc.gridx = 0; gbc.gridy = y; gbc.anchor = GridBagConstraints.EAST; gbc.fill = GridBagConstraints.NONE; formPanel.add(new JLabel("Environment:"), gbc);
        gbc.gridx = 1; gbc.gridy = y++; gbc.gridwidth = 3; gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0; formPanel.add(environmentField, gbc); gbc.weightx = 0.0; gbc.gridwidth = 1;

        gbc.gridy = y;
        gbc.gridx = 0; gbc.anchor = GridBagConstraints.EAST; gbc.fill = GridBagConstraints.NONE; formPanel.add(new JLabel("Project:"), gbc);
        gbc.gridx = 1; gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 0.5; formPanel.add(projectCombo, gbc);
        gbc.gridx = 2; gbc.anchor = GridBagConstraints.EAST; gbc.fill = GridBagConstraints.NONE; gbc.weightx = 0; formPanel.add(new JLabel("Priority:"), gbc);
        gbc.gridx = 3; gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 0.5; formPanel.add(priorityCombo, gbc);
        y++; gbc.weightx = 0.0;

        gbc.gridy = y;
        gbc.gridx = 0; gbc.anchor = GridBagConstraints.EAST; gbc.fill = GridBagConstraints.NONE; formPanel.add(new JLabel("Status:"), gbc);
        gbc.gridx = 1; gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 0.5; formPanel.add(statusCombo, gbc);
        gbc.gridx = 2; gbc.anchor = GridBagConstraints.EAST; gbc.fill = GridBagConstraints.NONE; gbc.weightx = 0; formPanel.add(new JLabel("Assignee:"), gbc);
        gbc.gridx = 3; gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 0.5; formPanel.add(assigneeCombo, gbc);
        y++; gbc.weightx = 0.0;

        gbc.gridy = y;
        gbc.gridx = 0; gbc.anchor = GridBagConstraints.EAST; gbc.fill = GridBagConstraints.NONE; formPanel.add(new JLabel("Reporter:"), gbc);
        gbc.gridx = 1; gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 0.5; formPanel.add(reporterField, gbc);
        gbc.gridx = 2; gbc.anchor = GridBagConstraints.EAST; gbc.fill = GridBagConstraints.NONE; gbc.weightx = 0; formPanel.add(new JLabel("Created:"), gbc);
        gbc.gridx = 3; gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 0.5; formPanel.add(createdDateField, gbc);
        y++; gbc.weightx = 0.0;

        // Add Resolved Date Field
        gbc.gridy = y;
        gbc.gridx = 0; gbc.anchor = GridBagConstraints.EAST; gbc.fill = GridBagConstraints.NONE; formPanel.add(new JLabel("Resolved:"), gbc);
        gbc.gridx = 1; gbc.anchor = GridBagConstraints.WEST; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 0.5; formPanel.add(resolvedDateField, gbc);
        // Placeholders for alignment if needed
        gbc.gridx = 2; gbc.fill = GridBagConstraints.NONE; gbc.weightx = 0; formPanel.add(new JLabel(""), gbc);
        gbc.gridx = 3; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 0.5; formPanel.add(new JLabel(""), gbc);
        y++; gbc.weightx = 0.0;


        dialog.add(formPanel, BorderLayout.CENTER);

        JPanel buttonPanelContainer = new JPanel(new FlowLayout(FlowLayout.RIGHT)); buttonPanelContainer.setOpaque(false);
        JButton saveButton = new JButton("Save Changes"); styleButton(saveButton, COLOR_SUCCESS, COLOR_BUTTON_TEXT_LIGHT);
        JButton closeButton = new JButton("Close"); styleButton(closeButton, COLOR_SECONDARY, COLOR_BUTTON_TEXT_LIGHT);

        saveButton.setVisible(isGenerallyEditable);
        buttonPanelContainer.add(saveButton);
        buttonPanelContainer.add(closeButton);
        dialog.add(buttonPanelContainer, BorderLayout.SOUTH);

        closeButton.addActionListener(e -> dialog.dispose());
        saveButton.addActionListener(e -> {
            if (!isGenerallyEditable) return;

            if (titleField.getText().trim().isEmpty()) {
                JOptionPane.showMessageDialog(dialog, "Bug Title cannot be empty.", "Validation Error", JOptionPane.WARNING_MESSAGE); return;
            }

            if(titleField.isEditable()) bug.setTitle(titleField.getText().trim());
            if(descriptionArea.isEditable()) bug.setDescription(descriptionArea.getText().trim());
            if(stepsArea.isEditable()) bug.setStepsToReproduce(stepsArea.getText().trim());
            if(environmentField.isEditable()) bug.setEnvironment(environmentField.getText().trim());
            if(priorityCombo.isEnabled()) bug.setPriority((String) priorityCombo.getSelectedItem());

            if (statusCombo.isEnabled()) {
                bug.setStatus((String) statusCombo.getSelectedItem()); // This will update resolvedDate on the bug object
            }

            if (projectCombo.isEnabled()) {
                Project selectedProject = (Project) projectCombo.getSelectedItem();
                if (selectedProject == null || selectedProject.getProjectId() <= 0) {
                    JOptionPane.showMessageDialog(dialog, "Please select a valid project.", "Validation Error", JOptionPane.WARNING_MESSAGE);
                    return;
                }
                bug.setProjectId(selectedProject.getProjectId());
            }

            if (assigneeCombo.isEnabled()) {
                User selectedAssigneeUser = (User) assigneeCombo.getSelectedItem();
                bug.setAssigneeUsername(selectedAssigneeUser != null ? selectedAssigneeUser.getUsername() : null);
            }

            if (tracker.updateBug(bug)) {
                JOptionPane.showMessageDialog(dialog, "Bug #" + bug.getId() + " updated successfully.", "Update Success", JOptionPane.INFORMATION_MESSAGE);
                if (refreshCallback != null) SwingUtilities.invokeLater(refreshCallback);
                dialog.dispose();
            } else {
                JOptionPane.showMessageDialog(dialog, "Failed to update bug #" + bug.getId() + ".", "Update Error", JOptionPane.ERROR_MESSAGE);
            }
        });
        dialog.setVisible(true);
    }


    public static void main(String[] args) {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (Exception e) {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception e2) {
                e2.printStackTrace();
            }
        }

        UIManager.put("Label.font", FONT_LABEL);
        UIManager.put("TextField.font", FONT_GENERAL);
        UIManager.put("TextField.margin", new Insets(2, 5, 2, 5));
        UIManager.put("PasswordField.font", FONT_GENERAL);
        UIManager.put("PasswordField.margin", new Insets(2, 5, 2, 5));
        UIManager.put("TextArea.font", FONT_GENERAL);
        UIManager.put("TextArea.margin", new Insets(5, 5, 5, 5));
        UIManager.put("ComboBox.font", FONT_GENERAL);
        UIManager.put("Button.font", FONT_BOLD);
        UIManager.put("OptionPane.messageFont", FONT_GENERAL);
        UIManager.put("OptionPane.buttonFont", FONT_BOLD);
        UIManager.put("TitledBorder.font", FONT_BOLD);
        UIManager.put("TitledBorder.titleColor", COLOR_DARK);
        UIManager.put("Table.font", FONT_TABLE_CELL);
        UIManager.put("TableHeader.font", FONT_TABLE_HEADER);
        UIManager.put("ToolTip.background", Color.YELLOW);
        UIManager.put("ToolTip.foreground", Color.BLACK);

        SwingUtilities.invokeLater(() -> new MainApplicationFrame());
    }
}

// Separate utility class for table column resizing logic
class TableColumnResizer {
    public static void setFixedColumnWidth(JTable table, int columnIndex, int width) {
        if (table == null || table.getColumnModel() == null || columnIndex < 0 || columnIndex >= table.getColumnCount()) return;
        TableColumn column = table.getColumnModel().getColumn(columnIndex);
        column.setMinWidth(width);
        column.setMaxWidth(width);
        column.setPreferredWidth(width);
    }

    public static void adjustColumnPreferredWidths(JTable table) {
        if (table == null || table.getColumnModel() == null) return;

        final int spacing = table.getIntercellSpacing().width;

        for (int column = 0; column < table.getColumnCount(); column++) {
            TableColumn tableColumn = table.getColumnModel().getColumn(column);

            // Skip columns that have a fixed width set
            if (tableColumn.getMinWidth() == tableColumn.getMaxWidth() && tableColumn.getMinWidth() > 0) {
                tableColumn.setPreferredWidth(tableColumn.getMinWidth());
                continue;
            }

            int preferredWidth = tableColumn.getMinWidth(); // Start with minimum width
            int maxWidth = tableColumn.getMaxWidth();

            // Check header width
            TableCellRenderer headerRenderer = tableColumn.getHeaderRenderer();
            if (headerRenderer == null) {
                headerRenderer = table.getTableHeader().getDefaultRenderer();
            }
            if (headerRenderer != null) {
                Component headerComp = headerRenderer.getTableCellRendererComponent(table, tableColumn.getHeaderValue(), false, false, -1, column);
                if (headerComp != null) {
                    // Add padding to header text
                    preferredWidth = Math.max(preferredWidth, headerComp.getPreferredSize().width + spacing * 2 + 15);
                }
            }

            // Check cell widths (sample rows for performance)
            int maxCheckRows = Math.min(table.getRowCount(), 100); // Check up to 100 rows
            for (int row = 0; row < maxCheckRows; row++) {
                if (row < table.getRowCount()) { // Ensure row index is valid
                    Object cellValue = table.getValueAt(row, column);
                    if(cellValue != null){ // Check if cell value is not null
                        TableCellRenderer cellRenderer = table.getCellRenderer(row, column);
                        if (cellRenderer != null) {
                            Component c = table.prepareRenderer(cellRenderer, row, column);
                            if (c != null) {
                                // Add padding to cell text
                                preferredWidth = Math.max(preferredWidth, c.getPreferredSize().width + spacing * 2 + 10);
                            }
                        }
                    }
                }
            }

            // Ensure a minimum reasonable width
            preferredWidth = Math.max(preferredWidth, 75);

            // Apply maximum width constraint if set
            if (maxWidth > 0 && maxWidth < Integer.MAX_VALUE) {
                preferredWidth = Math.min(maxWidth, preferredWidth);
            }
            // Optional: Apply an overall maximum width cap
            preferredWidth = Math.min(preferredWidth, 500);

            tableColumn.setPreferredWidth(preferredWidth);
        }
    }
}