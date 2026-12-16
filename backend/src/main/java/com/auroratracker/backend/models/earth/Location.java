package com.auroratracker.backend.models.earth;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class Location {

    private double latitude = 1;
    private double longitude= 2;


    public Location(double latitude, double longitude) {
        this.latitude = latitude;
        this.longitude = longitude;
    }


    @Override
    public String toString(){
        return "Latitude: " + latitude + "\nLongitude: " + longitude;
    }
}
