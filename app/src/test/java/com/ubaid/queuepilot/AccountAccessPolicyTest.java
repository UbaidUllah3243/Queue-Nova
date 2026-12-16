package com.ubaid.queuepilot;
import com.ubaid.queuepilot.utils.AccountAccessPolicy;
import org.junit.Test;
import static org.junit.Assert.*;
public class AccountAccessPolicyTest {
    @Test public void activeCustomer() { assertEquals(AccountAccessPolicy.Route.CUSTOMER, AccountAccessPolicy.route("a","a","CUSTOMER","ACTIVE")); }
    @Test public void activeStaff() { assertEquals(AccountAccessPolicy.Route.ORGANIZATION, AccountAccessPolicy.route("a","a","STAFF","ACTIVE")); }
    @Test public void activeAdmin() { assertEquals(AccountAccessPolicy.Route.ORGANIZATION, AccountAccessPolicy.route("a","a","ADMIN","ACTIVE")); }
    @Test public void suspended() { assertEquals(AccountAccessPolicy.Route.BLOCKED, AccountAccessPolicy.route("a","a","ADMIN","SUSPENDED")); }
    @Test public void wrongUid() { assertEquals(AccountAccessPolicy.Route.BLOCKED, AccountAccessPolicy.route("a","b","CUSTOMER","ACTIVE")); }
    @Test public void unknownRole() { assertEquals(AccountAccessPolicy.Route.BLOCKED, AccountAccessPolicy.route("a","a","OTHER","ACTIVE")); }
    @Test public void nullUid() { assertEquals(AccountAccessPolicy.Route.BLOCKED, AccountAccessPolicy.route(null,"a","CUSTOMER","ACTIVE")); }
    @Test public void validMember() { assertTrue(AccountAccessPolicy.membershipAllowed("a","org","STAFF","a","org","STAFF",true)); }
    @Test public void foreignOrg() { assertFalse(AccountAccessPolicy.membershipAllowed("a","org","STAFF","a","other","STAFF",true)); }
    @Test public void wrongRole() { assertFalse(AccountAccessPolicy.membershipAllowed("a","org","ADMIN","a","org","STAFF",true)); }
    @Test public void inactiveMember() { assertFalse(AccountAccessPolicy.membershipAllowed("a","org","STAFF","a","org","STAFF",false)); }
    @Test public void customerCannotUseMember() { assertFalse(AccountAccessPolicy.membershipAllowed("a","org","CUSTOMER","a","org","CUSTOMER",true)); }
    @Test public void matchingSelectedRole() { assertTrue(AccountAccessPolicy.requestedRoleMatches("ADMIN","ADMIN")); }
    @Test public void customerCannotSelectAdmin() { assertFalse(AccountAccessPolicy.requestedRoleMatches("ADMIN","CUSTOMER")); }
    @Test public void staffCannotSelectCustomer() { assertFalse(AccountAccessPolicy.requestedRoleMatches("CUSTOMER","STAFF")); }
    @Test public void unknownRequestedRoleDenied() { assertFalse(AccountAccessPolicy.requestedRoleMatches("OTHER","OTHER")); }
    @Test public void restoredSessionStillUsesVerifiedProfile() { assertTrue(AccountAccessPolicy.requestedRoleMatches(null,"STAFF")); }
}
