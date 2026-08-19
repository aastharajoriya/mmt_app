package com.aastha.service;

import com.aastha.bindings.Passenger;
import com.aastha.bindings.Ticket;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Arrays;
import java.util.List;

@Service
public class MakeMyTripService {

    public Ticket bookTicket(Passenger p) {

        String apiUrl = "http://44.222.219.214:8080/ticket";

        RestTemplate rt = new RestTemplate();

        ResponseEntity<Ticket> forEntity =
                rt.postForEntity(apiUrl, p, Ticket.class);

        Ticket body = forEntity.getBody();

        return body;
    }

    public List<Ticket> getAllTickets() {

        String url = "http://44.222.219.214:8080/tickets";

        RestTemplate rt = new RestTemplate();

        ResponseEntity<Ticket[]> forEntity =
                rt.getForEntity(url, Ticket[].class);

        Ticket[] body = forEntity.getBody();

        List<Ticket> tickets = Arrays.asList(body);

        return tickets;
    }
}