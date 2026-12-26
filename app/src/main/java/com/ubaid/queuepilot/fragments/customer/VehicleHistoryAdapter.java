package com.ubaid.queuepilot.fragments.customer;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Button;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.ubaid.queuepilot.R;
import com.ubaid.queuepilot.models.ServiceRecordModel;
import java.text.DateFormat;
import java.util.Objects;
import java.util.function.Consumer;

/** Virtualized, paginated vehicle logbook. */
final class VehicleHistoryAdapter extends ListAdapter<ServiceRecordModel,VehicleHistoryAdapter.Holder> {
    private final Consumer<ServiceRecordModel> review;
    VehicleHistoryAdapter(Consumer<ServiceRecordModel> review) {
        super(new DiffUtil.ItemCallback<ServiceRecordModel>() {
            @Override public boolean areItemsTheSame(@NonNull ServiceRecordModel a,@NonNull ServiceRecordModel b) {
                return Objects.equals(a.getRecordId(),b.getRecordId());
            }
            @Override public boolean areContentsTheSame(@NonNull ServiceRecordModel a,@NonNull ServiceRecordModel b) {
                return Objects.equals(a.getServiceName(),b.getServiceName()) &&
                    Objects.equals(a.getVehicleLabel(),b.getVehicleLabel()) &&
                    Objects.equals(a.getCompletedAt(),b.getCompletedAt()) &&
                    Objects.equals(a.getOdometerKm(),b.getOdometerKm()) &&
                    Objects.equals(a.getServiceNotes(),b.getServiceNotes()) &&
                    Objects.equals(a.getAppointmentId(),b.getAppointmentId());
            }
        });this.review=review;
    }
    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent,int viewType){
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_vehicle_history,parent,false));
    }
    @Override public void onBindViewHolder(@NonNull Holder h,int position){
        ServiceRecordModel item=getItem(position);
        h.service.setText(item.getServiceName()==null?"Vehicle service":item.getServiceName());
        String when=item.getCompletedAt()==null?"Date unavailable":DateFormat.getDateTimeInstance().format(item.getCompletedAt().toDate());
        String details=(item.getAppointmentId()==null?"Queue service":"Scheduled visit")+" • "+when;
        if(item.getVehicleLabel()!=null)details+="\n"+item.getVehicleLabel();
        if(item.getOdometerKm()!=null)details+="\n"+item.getOdometerKm()+" km";
        if(item.getServiceNotes()!=null&&!item.getServiceNotes().isEmpty())details+="\n"+item.getServiceNotes();
        h.details.setText(details);
        h.review.setOnClickListener(v->{int i=h.getBindingAdapterPosition();if(i!=RecyclerView.NO_POSITION)review.accept(getItem(i));});
    }
    static final class Holder extends RecyclerView.ViewHolder{
        final TextView service,details;final Button review;
        Holder(View v){super(v);service=v.findViewById(R.id.historyService);details=v.findViewById(R.id.historyDetails);review=v.findViewById(R.id.historyReview);}
    }
}
