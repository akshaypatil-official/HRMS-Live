package com.org.ServiceImpl;

import java.util.List;
import org.springframework.stereotype.Service;

import com.org.Entity.Purchase;
import com.org.Entity.User;
import com.org.Repository.PurchaseRepository;
import com.org.Repository.UserRepository;
import com.org.Service.PurchaseService;

@Service
public class PurchaseServiceImpl implements PurchaseService {

	private final PurchaseRepository purchaseRepository;

	private final UserRepository userRepo;


	PurchaseServiceImpl(PurchaseRepository purchaseRepository, UserRepository userRepo) {
		this.purchaseRepository = purchaseRepository;
		this.userRepo = userRepo;
	}

	
	@Override
	public List<Purchase> getPurchasesByUser(String email) {
		User user = userRepo.findByEmail(email);
		return purchaseRepository.findByUser(user);
	}

	@Override
	public List<Purchase> getAllPurchases() {
	    return purchaseRepository.findAll(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "date")); 
	}
	
	@Override
	public Purchase getPurchaseById(long id) {
		return purchaseRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Purchase not found with id: " + id));
	}

	@Override
	public void deletePurchase(long id) {
		purchaseRepository.deleteById(id);
	}

	 @Override
	    public void savePurchase(Purchase purchase, String username) {
	        User user = userRepo.findByEmail(username); 
	        
	        if (user == null) {
	            throw new RuntimeException("User not found in database");
	        }
	        purchase.setUser(user);
	     
	        purchaseRepository.save(purchase);
	    }

	 @Override
	    public List<Purchase> findAll() {
	   
	        return purchaseRepository.findAll();
	    }
}
