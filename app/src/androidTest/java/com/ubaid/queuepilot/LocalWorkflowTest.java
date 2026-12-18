package com.ubaid.queuepilot;

import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.ubaid.queuepilot.analytics.AnalyticsReport;
import com.ubaid.queuepilot.domain.BusinessClock;
import com.ubaid.queuepilot.firebase.FirebaseManager;
import com.ubaid.queuepilot.models.*;
import com.ubaid.queuepilot.repositories.*;
import org.junit.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

/** Run on a fresh seeded suite. Every success requires a server acknowledgement. */
public class LocalWorkflowTest {
    private final AuthRepository auth=new AuthRepository();
    private final VehicleRepository garage=new VehicleRepository();
    private final CommandRepository commands=new CommandRepository();
    private final QueueOperationsRepository ops=new QueueOperationsRepository();
    private final TokenRepository tokens=new TokenRepository();
    private final CustomerAppointmentRepository bookings=new CustomerAppointmentRepository();
    private final AppointmentRepository visits=new AppointmentRepository();
    private final AppointmentOperationsRepository reception=new AppointmentOperationsRepository();
    private final CounterRepository bays=new CounterRepository();
    private <T> RepositoryResult<T> waitFor(Task<RepositoryResult<T>> t)throws Exception{
        return Tasks.await(t,40,TimeUnit.SECONDS);
    }
    private <T> T ok(Task<RepositoryResult<T>> t)throws Exception{
        RepositoryResult<T> result=waitFor(t);
        assertTrue(result.getMessage(),result.isSuccess());
        return result.getData();
    }
    private void login(String user)throws Exception{
        auth.signOut();
        assertEquals(user,ok(auth.signIn(user+"@example.test","Local-only-42!")).getUid());
    }
    @Before public void isolated(){
        new FirebaseConnectionInstrumentedTest().configuredFirebaseInstancesAreAvailable();
        auth.signOut();
    }
    @After public void finish(){auth.signOut();}

    @Test public void transport()throws Exception{
        String down=InstrumentationRegistry.getArguments().getString("offline","");
        if(down.equals("auth")){
            assertEquals(RepositoryError.NETWORK,waitFor(auth.signIn("c1@example.test","Local-only-42!")).getError());
            assertNull(FirebaseManager.getInstance().getCurrentUserId());
            return;
        }
        login("c1");
        if(down.equals("firestore")){
            assertEquals(RepositoryError.NETWORK,waitFor(garage.listMyVehicles()).getError());
            return;
        }
        RepositoryResult<String> result=waitFor(commands.submit("open","org","A","sid","wash"));
        assertEquals(down.equals("command")?RepositoryError.NETWORK:RepositoryError.PERMISSION_DENIED,result.getError());
        assertFalse(ok(garage.listMyVehicles()).isEmpty());
    }

    @Test public void catalogCursorIsSessionScoped() throws Exception {
        login("c1");
        class SmallPage extends BaseRepository {
            Task<RepositoryResult<List<OrganizationModel>>> first() {
                return page(collection("organizations").whereEqualTo("isActive",true)
                        .whereEqualTo("industry","AUTOMOTIVE"), OrganizationModel.class, uid(), 1);
            }
        }
        List<OrganizationModel> first = ok(new SmallPage().first());
        assertTrue(ServerPage.canContinue(first));
        List<OrganizationModel> second = ok(ServerPage.next(first));
        assertEquals(1,second.size());
        assertNotEquals(first.get(0).getOrganizationId(),second.get(0).getOrganizationId());
        login("c2");
        assertFalse(waitFor(ServerPage.next(first)).isSuccess());
    }

    @Test public void liveInboxAndSessionFence()throws Exception{
        login("c1");
        RecordFeed<NotificationModel> feed=RecordFeed.inbox();
        assertFalse(ok(feed.first()).items.isEmpty());
        java.util.concurrent.CountDownLatch signal=new java.util.concurrent.CountDownLatch(1);
        class Screen implements androidx.lifecycle.LifecycleOwner {
            final androidx.lifecycle.LifecycleRegistry lifecycle=new androidx.lifecycle.LifecycleRegistry(this);
            public androidx.lifecycle.Lifecycle getLifecycle(){return lifecycle;}
        }
        Screen screen=new Screen();
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            feed.observe(screen,r->{if(r.isSuccess()&&!r.getData().items.isEmpty())signal.countDown();});
            screen.lifecycle.setCurrentState(androidx.lifecycle.Lifecycle.State.STARTED);
        });
        try{assertTrue(signal.await(20,TimeUnit.SECONDS));}
        finally{InstrumentationRegistry.getInstrumentation().runOnMainSync(()->
                screen.lifecycle.setCurrentState(androidx.lifecycle.Lifecycle.State.DESTROYED));}
        login("c2");
        assertFalse(waitFor(feed.first()).isSuccess());
    }

    @Test public void queueThroughHistory()throws Exception{
        login("admina");
        String day=BusinessClock.PILOT.day(System.currentTimeMillis());
        QueueRepository queues=new QueueRepository();
        if(ok(queues.listServiceQueues("A","wash",day)).isEmpty())ok(ops.openToday("A","wash"));
        String q=ok(queues.listServiceQueues("A","wash",day)).get(0).getQueueId();
        login("c1");
        String vehicle=garage.newVehicleId();
        VehicleModel v=new VehicleModel();
        v.setVehicleId(vehicle);v.setUserId("c1");v.setManufacturer("Demo");v.setModel("City");
        v.setRegistrationNumber("QA-" + java.util.UUID.randomUUID().toString().substring(0, 8).toUpperCase(java.util.Locale.ROOT));v.setVehicleType("CAR");v.setFuelType("PETROL");
        v.setManufacturingYear(2020L);v.setColor("Red");
        ok(garage.createVehicle(v));
        v=ok(garage.getVehicle(vehicle));v.setColor("Blue");ok(garage.updateVehicle(v));
        assertFalse(waitFor(garage.updateVehicle(v)).isSuccess());
        v=ok(garage.getVehicle(vehicle));
        assertEquals("Blue",v.getColor());
        String id=ok(new CustomerQueueRepository().join(q,vehicle));
        assertEquals("0",ok(commands.submit("position","record",id)));
        login("c2");
        assertFalse(waitFor(commands.submit("position","record",id)).isSuccess());
        login("c1");
        assertFalse(waitFor(garage.setActive(vehicle,v.getUpdatedAt(),false)).isSuccess());
        login("s1");
        assertEquals(1,ok(bays.listServiceCounters("A","wash")).size());
        TokenModel head=ok(ops.nextWaiting("A","wash",q)).get(0);
        assertEquals(id,head.getTokenId());assertNull(head.getUserId());
        ok(ops.move("A","wash",q,head,"CALLED","","b1"));
        assertEquals(id,ok(ops.activeTokens("A","wash",q)).get(0).getTokenId());
        TokenModel called=ok(tokens.getToken(id));
        assertFalse(waitFor(ops.move("A","wash",q,called,"SERVING","")).isSuccess());
        login("c1");
        String code=ok(commands.submit("pass","kind","T","record",id));
        login("s2");
        assertFalse(waitFor(tokens.getToken(id)).isSuccess());
        assertFalse(waitFor(commands.submit("inspect","kind","T","org","A","sid","wash","code",code)).isSuccess());
        login("s1");
        assertEquals(id,ok(commands.submit("inspect","kind","T","org","A","sid","wash","queue",q,"code",code)));
        ok(commands.submit("redeem","kind","T","org","A","sid","wash","queue",q,"record",id,
                "code",code,"revision",ok(tokens.getToken(id)).getRevision()));
        TokenModel arrived=ok(tokens.getToken(id));assertNotNull(arrived.getArrivedAt());
        assertFalse(waitFor(commands.submit("redeem","kind","T","org","A","sid","wash","queue",q,
                "record",id,"code",code,"revision",arrived.getRevision())).isSuccess());
        ok(ops.move("A","wash",q,arrived,"SERVING",""));
        login("admina");
        assertEquals(id, ok(bays.getCounter("b1")).getOccupancy().get("recordId"));
        AnalyticsReport live = ok(new BusinessAnalyticsRepository().load("A","wash",
                new AnalyticsReport.Window(System.currentTimeMillis(), 1)));
        assertEquals(1, live.currentServing);
        login("s1");
        ok(ops.move("A","wash",q,ok(tokens.getToken(id)),"COMPLETED","Done"));
        assertNull(ok(bays.getCounter("b1")).getOccupancy());
        assertTrue(ok(queues.finishedOn("A","wash",day))>=1);
        login("c1");
        assertEquals("COMPLETED",ok(tokens.getToken(id)).getStatus());
        assertTrue(ok(RecordFeed.inbox().first()).items.stream().anyMatch(message ->
                id.equals(message.getRecordId()) && "TOKEN".equals(message.getRecordType())
                && "COMPLETED".equals(message.getType())));
        login("admina");
        AnalyticsReport finished = ok(new BusinessAnalyticsRepository().load("A","wash",
                new AnalyticsReport.Window(System.currentTimeMillis(), 1)));
        assertEquals(0, finished.currentServing);
        assertEquals(live.tokensFinished + 1, finished.tokensFinished);
        assertTrue(finished.csv().contains("Token completions by finish date," + finished.tokensFinished + "\r\n"));
        login("c1");
        assertEquals(id,ok(new ServiceRecordRepository().listMyVehicleHistory(vehicle)).get(0).getTokenId());
        NotificationRepository inbox=new NotificationRepository();
        NotificationModel note=ok(inbox.listMyNotifications()).get(0);
        assertEquals(id,note.getRecordId());ok(inbox.markRead(note.getNotificationId()));
        assertTrue(ok(inbox.listMyNotifications()).stream().anyMatch(row ->
                note.getNotificationId().equals(row.getNotificationId()) && Boolean.TRUE.equals(row.getIsRead())));
        ok(garage.setActive(vehicle,v.getUpdatedAt(),false));
        VehicleModel archived = ok(garage.getVehicle(vehicle));
        assertEquals(Boolean.FALSE, archived.getIsActive());
        ok(garage.setActive(vehicle,archived.getUpdatedAt(),true));
        assertEquals(Boolean.TRUE, ok(garage.getVehicle(vehicle)).getIsActive());
        assertEquals(id,ok(new ServiceRecordRepository().listMyVehicleHistory(vehicle)).get(0).getTokenId());
        CustomerQueueRepository admission = new CustomerQueueRepository();
        String waiting = ok(admission.join(q,vehicle));
        TokenModel before = ok(tokens.getToken(waiting));
        ok(admission.cancel(before));
        assertFalse(waitFor(admission.cancel(before)).isSuccess());
        assertEquals("CANCELLED",ok(tokens.getToken(waiting)).getStatus());
        login("admina");
        AnalyticsReport report=ok(new BusinessAnalyticsRepository().load("A",new AnalyticsReport.Window(System.currentTimeMillis(),1)));
        AnalyticsReport filtered=ok(new BusinessAnalyticsRepository().load("A","wash",report.window));
        assertEquals(report.tokensFinished,filtered.tokensFinished);
        assertTrue(filtered.cancelled >= 1);
        for (int days : new int[]{7,30}) {
            AnalyticsReport period = ok(new BusinessAnalyticsRepository().load("A","wash",
                    new AnalyticsReport.Window(System.currentTimeMillis(), days)));
            assertFalse(period.partial);
            assertEquals(days, period.daily.size());
            assertEquals(period.issued, period.daily.values().stream().mapToInt(Integer::intValue).sum());
            assertTrue(period.csv().contains("Tokens issued," + period.issued + "\r\n"));
            assertFalse(period.csv().contains(vehicle));
        }
        assertTrue(report.tokensFinished>=1);assertEquals(0,report.currentServing);assertEquals(0,report.invalid);
    }

    @Test public void visitThroughHistory()throws Exception{
        login("s2");
        long start=System.currentTimeMillis()+900000L;
        ok(reception.publish("A","wash","b2",start));
        ok(reception.publish("A","wash","b2",start+3600000));
        AppointmentSlotRepository offers=new AppointmentSlotRepository();
        login("c1");
        assertFalse(ok(new AppointmentSlotRepository().listAvailableSlots("A","wash",Timestamp.now())).isEmpty());
        AppointmentSlotModel one=ok(offers.getSlot("b2~"+start)),two=ok(offers.getSlot("b2~"+(start+3600000)));
        String id=ok(bookings.book("A","wash","vehicle-c1",one,"Test"));
        assertFalse(waitFor(bookings.book("A","wash","vehicle-c1",one,"Test")).isSuccess());
        assertEquals(id,ok(bookings.reschedule("A","wash","vehicle-c1",two,"Test",ok(visits.getAppointment(id)))));
        ok(bookings.cancel(ok(visits.getAppointment(id))));
        assertEquals("CANCELLED",ok(visits.getAppointment(id)).getStatus());
        final String cancelled = id;
        login("s2");
        assertTrue(ok(visits.listServiceAppointmentsForStaff("A","wash")).stream().anyMatch(row ->
                cancelled.equals(row.getAppointmentId()) && "CANCELLED".equals(row.getStatus())));
        login("c1");
        one=ok(offers.getSlot("b2~"+start));
        id=ok(bookings.book("A","wash","vehicle-c1",one,"Check in"));
        String code=ok(commands.submit("pass","kind","A","record",id));
        login("s2");
        assertFalse(ok(visits.listServiceAppointmentsForStaff("A","wash")).isEmpty());
        assertEquals(id, ok(visits.nextForStaff("A", "wash", System.currentTimeMillis())).get(0).getAppointmentId());
        ok(commands.submit("redeem","kind","A","org","A","sid","wash","code",code,
                "record",id,"revision",ok(visits.getAppointment(id)).getRevision()));
        assertEquals(id,ok(bays.getCounter("b2")).getOccupancy().get("recordId"));
        login("admina");
        assertEquals(id, ok(bays.getCounter("b2")).getOccupancy().get("recordId"));
        AnalyticsReport beforeFinish = ok(new BusinessAnalyticsRepository().load("A","wash",
                new AnalyticsReport.Window(System.currentTimeMillis(), 1)));
        assertEquals(1, beforeFinish.currentVisits);
        login("s2");
        ok(reception.complete(ok(visits.getAppointment(id))));
        assertNull(ok(bays.getCounter("b2")).getOccupancy());
        login("c1");
        assertEquals("COMPLETED",ok(visits.getAppointment(id)).getStatus());
        final String record = id;
        assertTrue(ok(RecordFeed.inbox().first()).items.stream().anyMatch(message ->
                record.equals(message.getRecordId()) && "VISIT".equals(message.getRecordType())
                && "COMPLETED".equals(message.getType())));
        login("admina");
        AnalyticsReport afterFinish = ok(new BusinessAnalyticsRepository().load("A","wash", beforeFinish.window));
        assertEquals(beforeFinish.visitsFinished + 1, afterFinish.visitsFinished);
        assertEquals(0, afterFinish.currentVisits);
    }
}
