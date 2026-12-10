package org.webteam.hgucgv.club.service;

import org.springframework.stereotype.Service;
import org.webteam.hgucgv.club.dto.ClubResponse;
import org.webteam.hgucgv.club.repository.ClubRepository;

import java.util.List;
@Service
public class ClubService {

    final public ClubRepository clubRepository;

    public ClubService(ClubRepository clubRepository){
        this.clubRepository = clubRepository;
    }

    public List<ClubResponse> findAllClub(){
        return clubRepository.findAll().stream().map(ClubResponse::from).toList();
    }


}
