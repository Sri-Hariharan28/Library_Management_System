package com.codethon.library.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.demo.seed")
public class DemoSeedProperties {

    private boolean enabled = false;
    private AccountSpec librarian = new AccountSpec();
    private MemberSpec member = new MemberSpec();

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public AccountSpec getLibrarian() { return librarian; }
    public void setLibrarian(AccountSpec librarian) { this.librarian = librarian; }
    public MemberSpec getMember() { return member; }
    public void setMember(MemberSpec member) { this.member = member; }

    public static class AccountSpec {
        private String email = "";
        private String name = "";
        private String password = "";
        private String department = "Library";
        private String staffId = "";

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
        public String getDepartment() { return department; }
        public void setDepartment(String department) { this.department = department; }
        public String getStaffId() { return staffId; }
        public void setStaffId(String staffId) { this.staffId = staffId; }
    }

    public static class MemberSpec extends AccountSpec {
        private String collegeId = "";

        public String getCollegeId() { return collegeId; }
        public void setCollegeId(String collegeId) { this.collegeId = collegeId; }
    }
}
