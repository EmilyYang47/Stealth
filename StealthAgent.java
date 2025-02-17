package src.pas.stealth.agents;


// SYSTEM IMPORTS
import edu.cwru.sepia.action.Action;
import edu.cwru.sepia.environment.model.history.History.HistoryView;
import edu.cwru.sepia.environment.model.state.State.StateView;
import edu.cwru.sepia.environment.model.state.Unit.UnitView;
import edu.cwru.sepia.util.Direction;


import java.io.InputStream;
import java.io.OutputStream;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.HashSet; 
import java.util.PriorityQueue; // heap in java 
import java.util.Stack; 
import java.util.Set; 
import java.util.List; 

import edu.cwru.sepia.environment.model.state.ResourceNode;   

// JAVA PROJECT IMPORTS
import edu.bu.pas.stealth.agents.AStarAgent;                // the base class of your class
import edu.bu.pas.stealth.agents.AStarAgent.AgentPhase;     // INFILTRATE/EXFILTRATE enums for your state machine
import edu.bu.pas.stealth.agents.AStarAgent.ExtraParams;    // base class for creating your own params objects
import edu.bu.pas.stealth.graph.Vertex;                     // Vertex = coordinate
import edu.bu.pas.stealth.graph.Path;                       // see the documentation...a Path is a linked list



public class StealthAgent
    extends AStarAgent
{

    // Fields of this class
    // TODO: add your fields here! For instance, it might be a good idea to
    // know when you've killed the enemy townhall so you know when to escape!
    // TODO: implement the state machine for following a path once we calculate it
    //       this will for sure adding your own fields.
    private int enemyChebyshevSightLimit;
    
    //added fields 
    private Stack<Vertex> currentPlan = null;
    private Vertex nextVertexToMoveTo = null; 
    private Integer goldResourceNodeId = null;     // id of one gold deposit in game (used to lookup ResourceView from state)
    private Map<Vertex, Float> weightNearTree = null; 
    private Vertex originalVertex = null; 
    private HashSet<Vertex> enemySightLocation = new HashSet<>(); 


    public StealthAgent(int playerNum)
    {
        super(playerNum);

        this.enemyChebyshevSightLimit = -1; // invalid value....we won't know this until initialStep()
    }

    // TODO: add some getter methods for your fields! Thats the java way to do things!
    public final int getEnemyChebyshevSightLimit() { return this.enemyChebyshevSightLimit; }

    public void setEnemyChebyshevSightLimit(int i) { this.enemyChebyshevSightLimit = i; }

    // added getter and setter functions 
    public final Stack<Vertex> getCurrentPlan() { return this.currentPlan; }
    public final Vertex getNextVertexToMoveTo() { return this.nextVertexToMoveTo; } 
    public final Integer getGoldResourceNodeId() { return this.goldResourceNodeId; } 
    public final Map<Vertex, Float> getWeightNearTree() { return this.weightNearTree; } 
    public final Vertex getOriginalVertex() { return this.originalVertex; } 
    public final HashSet<Vertex> getEnemySightLocation() { return this.enemySightLocation; } 

    protected void setCurrentPlan(Stack<Vertex> newPlan) { this.currentPlan = newPlan; }
    private void setNextVertexToMoveTo(Vertex v) { this.nextVertexToMoveTo = v; } 
    private void setGoldResourceNodeId(Integer i) { this.goldResourceNodeId = i; } 
    private void setWeightNearTree(Map<Vertex, Float> m) { this.weightNearTree = m; } 
    private void setOriginalVertex(Vertex v) { this.originalVertex = v; } 
    private void setEnemySightLocation(HashSet<Vertex> enemySight) { this.enemySightLocation = enemySight; } 






    ///////////////////////////////////////// Sepia methods to override ///////////////////////////////////

    /**
        TODO: if you add any fields to this class it might be a good idea to initialize them here
              if they need sepia information!
     */
    @Override
    public Map<Integer, Action> initialStep(StateView state,
                                            HistoryView history)
    {
        super.initialStep(state, history); // call AStarAgent's initialStep() to set helpful fields and stuff
        // now some fields are set for us b/c we called AStarAgent's initialStep()
        // let's calculate how far away enemy units can see us...this will be the same for all units (except the base)
        // which doesn't have a sight limit (nor does it care about seeing you)
        // iterate over the "other" (i.e. not the base) enemy units until we get a UnitView that is not null
        UnitView otherEnemyUnitView = null;
        Iterator<Integer> otherEnemyUnitIDsIt = this.getOtherEnemyUnitIDs().iterator();
        while(otherEnemyUnitIDsIt.hasNext() && otherEnemyUnitView == null)
        {
            otherEnemyUnitView = state.getUnit(otherEnemyUnitIDsIt.next());
        }

        if(otherEnemyUnitView == null)
        {
            System.err.println("[ERROR] StealthAgent.initialStep: could not find a non-null 'other' enemy UnitView??");
            System.exit(-1);
        }

      
        // setup the goldResourceNodeId field 
        Integer goldResourceNodeId = null; 
        Set<Integer> sourceIDs = new HashSet<Integer>();
		for(Integer sourceID : state.getResourceNodeIds(ResourceNode.Type.GOLD_MINE))
        {
            sourceIDs.add(sourceID);
        }

        if(sourceIDs.size() != 1) 
        {
            System.err.println("[ERROR] ScriptedAgent.initialStep: there should be exactly one gold ");
			System.exit(-1); 
        } 
        goldResourceNodeId = sourceIDs.iterator().next();  

        // setup the weightNearTree field 
        Map<Vertex, Float> weights = new HashMap<>(); 
        int range = otherEnemyUnitView.getTemplateView().getRange(); 
		for(ResourceNode.ResourceView tree : state.getResourceNodes(ResourceNode.Type.TREE)) 
        {
            int treex = tree.getXPosition(); 
            int treey = tree.getYPosition(); 
            for (int i = 1; i <= range; i++) { 
                Set<int[]> arounds = new HashSet<>();
                for (int j = -i; j <= i; j++) { 
                    arounds.add(new int[] {treex + i, treey + j}); 
                    arounds.add(new int[] {treex - i, treey + j}); 
                }      
                for (int j = -i+1; j <= i-1; j++) { 
                    arounds.add(new int[] {treex + j, treey + i}); 
                    arounds.add(new int[] {treex + j, treey - i}); 
                }         
                //System.out.println(treex + " " + treey + " "); 
                //for (int[] pair : arounds) {
                //    System.out.println("[" + pair[0] + ", " + pair[1] + "]");
                //}
                for (int[] around : arounds) {
                    int currentx = around[0];
                    int currenty = around[1]; 
                    if (currentx >= 0  && currenty >= 0){
                    Vertex v = new Vertex(currentx, currenty); 
                    float newWeight = weights.getOrDefault(v, 0f) + (range + 1 - i) * 20f; 
                    //System.out.println(treex + " " + treey + "" + i + "" + v + ": " + newWeight); 
                    weights.put(v, newWeight); }
                } 
            } 
        }      
        // System.out.println(weights); 

        // get current position of friendly unit 
        UnitView myUnitView = state.getUnit(this.getMyUnitID());
        // get current position of enemy target unit 
        UnitView enemyBaseUnitView = state.getUnit(this.getEnemyBaseUnitID()); 
        
        this.setWeightNearTree(weights); 
        this.setGoldResourceNodeId(goldResourceNodeId); 
        this.setCurrentPlan(this.makePlan(new Vertex(myUnitView.getXPosition(), myUnitView.getYPosition()), 
                                            new Vertex(enemyBaseUnitView.getXPosition(),enemyBaseUnitView.getYPosition()), 
                                            state)); 
        this.setOriginalVertex(new Vertex(myUnitView.getXPosition(), myUnitView.getYPosition())); 

          // lookup an attribute from the unit's "template" (which you can find in the map .xml files)
        // When I specify the unit's (i.e. "footman"'s) xml template, I will use the "range" attribute
        // as the enemy sight limit
        this.setEnemyChebyshevSightLimit(otherEnemyUnitView.getTemplateView().getRange());



        return null;
    }

    /**
        TODO: implement me! This is the method that will be called every turn of the game.
              This method is responsible for assigning actions to all units that you control
              (which should only be a single footman in this game)
     */
    @Override
    public Map<Integer, Action> middleStep(StateView state,
                                           HistoryView history)
    {
        Map<Integer, Action> actions = new HashMap<Integer, Action>(); 

        /**
            I would suggest implementing a state machine here to calculate a path when neccessary.
            For instance beginning with something like:

            if(this.shouldReplacePlan(state))
            {
                // recalculate the plan
            }

            then after this, worry about how you will follow this path by submitting sepia actions
            the trouble is that we don't want to move on from a point on the path until we reach it
            so be sure to take that into account in your design

            once you have this working I would worry about trying to detect when you kill the townhall
            so that you implement escaping
         */ 


        UnitView myUnitView = state.getUnit(this.getMyUnitID());
        Vertex myUnitVertex = new Vertex(myUnitView.getXPosition(), myUnitView.getYPosition()); 
        UnitView EnemyBaseUnitView = state.getUnit(this.getEnemyBaseUnitID()); 

        //////// the logic need to be fixed here... and we need to avoid the enemy on our way back //////////// 
        if(!this.getCurrentPlan().isEmpty() && this.shouldReplacePlan(state, null))
        {
            // recalculate the plan 
            HashSet<Vertex> enemySight = new HashSet<>(); 
            int range = this.enemyChebyshevSightLimit; 
            Set<Integer> enemyIDs = this.getOtherEnemyUnitIDs(); 
            for (Integer enemyID : enemyIDs) { 
                UnitView enemy = state.getUnit(enemyID); 
                int x = enemy.getXPosition(); 
                int y = enemy.getYPosition(); 

                Set<int[]> arounds = new HashSet<>(); 
                for (int i = 1; i <= range; i++) { 
                for (int j = -i; j <= i; j++) { 
                    arounds.add(new int[] {x + i, y + j}); 
                    arounds.add(new int[] {x - i, y + j}); 
                }      
                for (int j = -i; j <= i; j++) { 
                    arounds.add(new int[] {x + j, y + i}); 
                    arounds.add(new int[] {x + j, y - i}); 
                }  }       
                

                for (int[] around : arounds) {
                    int newx = around[0];
                    int  newy = around[1]; 
                    enemySight.add(new Vertex(newx, newy)); 
                }                   
            } 
            System.out.println("around enemies: " + enemySight); 

            this.setEnemySightLocation(enemySight); 
            System.out.println("remaking plan "); 
            this.setCurrentPlan(this.makePlan(myUnitVertex, 
                                            new Vertex(EnemyBaseUnitView.getXPosition(),EnemyBaseUnitView.getYPosition()), 
                                            state));  
            System.out.println("plan remade!!!!!!!!! "); 


        }  
        
        if (EnemyBaseUnitView == null) { 
            this.setCurrentPlan(this.makePlan(myUnitVertex, 
                                            this.originalVertex, 
                                            state));   
        } 

        if(!this.getCurrentPlan().isEmpty() && (this.hasArrivedAtNextVertex(state)))
        {
            // pop off the next element of the plan
            this.setNextVertexToMoveTo(this.getCurrentPlan().pop());
            System.out.println("Moving to " + this.getNextVertexToMoveTo());
        }


        if(this.getNextVertexToMoveTo() != null && !this.getNextVertexToMoveTo().equals(myUnitVertex)) 
        {
            // try to go there
            actions.put(this.getMyUnitID(),
                        Action.createPrimitiveMove(this.getMyUnitID(),
                                                   this.getDirectionToMoveTo(myUnitVertex,
                                                                             this.getNextVertexToMoveTo())));
        } else
        {
            // enemy target is still alive
            if(EnemyBaseUnitView != null)
            {
                if(Math.abs(myUnitView.getXPosition() - EnemyBaseUnitView.getXPosition()) > 1 ||
                   Math.abs(myUnitView.getYPosition() - EnemyBaseUnitView.getYPosition()) > 1)
                {
                    System.err.println("ERROR: plan is empty, so we should be next to the enemy target"
                        + " it seems we're not. Cannot attack enemy.");
                } else
                {
                    System.out.println("attacking enemy");
                    actions.put(this.getMyUnitID(),
                        Action.createPrimitiveAttack(this.getMyUnitID(),
                                                     this.getEnemyBaseUnitID()));
                }
            }
        } 

        return actions;
    } 



    // added helper functions 
    protected Stack<Vertex> makePlan(Vertex src, Vertex goal, StateView state)
    {
        Path path = this.aStarSearch(src, goal, state, null); 

        // chop off the last vertex 
        if (goal != this.getOriginalVertex()) { 
        path = path.getParentPath(); } 

        // convert a Path into a Stack<Vertex>
        Stack<Vertex> plan = new Stack<Vertex>();
        while(path.getParentPath() != null)
        {
            plan.push(path.getDestination());
            path = path.getParentPath();
        }
        return plan;
    }  



    protected boolean hasArrivedAtNextVertex(StateView state)
    {
        UnitView myUnitView = state.getUnit(this.getMyUnitID());
        return this.getNextVertexToMoveTo() == null ||
            this.getNextVertexToMoveTo().equals(new Vertex(myUnitView.getXPosition(), myUnitView.getYPosition()));
    }

    ////////////////////////////////// End of Sepia methods to override //////////////////////////////////

    /////////////////////////////////// AStarAgent methods to override ///////////////////////////////////
    // a Node class: dst = the current Vertex, g = the cost from start node, h = the heuristic estimate of cost from start to goal, parent = the parent node of dst 
    static class Node implements Comparable<Node> { 
        Vertex dst; 
        float g, h; 
        // Node parent; 
        Node(Vertex dst, float g, float h) {
            this.dst = dst; 
            this.g = g; 
            this.h = h; 
            // this.parent = parent; 
        } 

        // calculates the total cost estimate f of dst 
        public float f() {return this.g + this.h; } 

        @Override
        public int compareTo(Node other) { 
            return (int) Float.compare(this.f(), other.f()); 
        } 
    } 


    public Collection<Vertex> getNeighbors(Vertex v,
                                           StateView state,
                                           ExtraParams extraParams)
    {   int[][] directions = {{0, 1}, {0, -1}, {1, 0}, {-1, 0}, {-1, -1}, {1, 1}, {1, -1}, {-1, 1}}; 
        int x = v.getXCoordinate(); 
        int y = v.getYCoordinate(); 
        Collection<Vertex> neighbors = new HashSet<>(); 
        for (int[] direction : directions) {
            int newx = x + direction[0];
            int newy = y + direction[1];
            
            if (state.inBounds(newx, newy) && !(state.isResourceAt(newx, newy) && state.resourceAt(newx, newy) != this.getGoldResourceNodeId())) {
                Vertex newVertex = new Vertex(newx, newy); 
                neighbors.add(newVertex); 
            
            } 
        } 
        return neighbors; 

    } 



    public Path aStarSearch(Vertex src,
                            Vertex dst,
                            StateView state,
                            ExtraParams extraParams)
    {   
        PriorityQueue<Node> openSet = new PriorityQueue<>(); // stores the explored paths, similar to the pq in dijkstra 
        Map<Vertex, Float> gScore = new HashMap<>(); // stores the minimum estimated cost from src to each explored Vertex. Key = Vertex, Value = its estimated cost
        Map<Vertex, Path> parents = new HashMap<>(); // stores the best path to reach corrent vertex 
        openSet.add(new Node(src, 0f, getHeuristicValue(src, dst, state))); 
        gScore.put(src, 0f); 
        parents.put(src, new Path(src)); 
        // System.out.println("start to search for the path"); 


        while (!openSet.isEmpty()) { 
            Node current = openSet.poll(); 
            // System.out.println(current.dst); 

            if (current.dst.equals(dst)) { 
                // System.out.println("Path found! " + gScore.get(current.dst)); 
                return parents.get(current.dst); 
            } 
            Collection<Vertex> neighbors = getNeighbors(current.dst, state, extraParams); 
            for (Vertex neighbor: neighbors) { 
                  
                if (!(this.getEnemySightLocation().contains(neighbor))) { 
                float neighborG = getEdgeWeight(current.dst, neighbor, state, extraParams); 
                float newG = gScore.get(current.dst) + neighborG; 
                if (newG < gScore.getOrDefault(neighbor, (float) Integer.MAX_VALUE)) { 
                    gScore.put(neighbor, newG); 
                    openSet.add(new Node(neighbor, newG, getHeuristicValue(neighbor, dst, state))); 
                    Path old = parents.get(current.dst); 
                    if (parents.getOrDefault(neighbor, null) != null) {  
                        parents.replace(neighbor, new Path(neighbor, neighborG + getHeuristicValue(neighbor, dst, state) - getHeuristicValue(current.dst, dst, state), old)); 
                    } else {parents.put(neighbor, new Path(neighbor, neighborG, old));} 
                }  
                }  else {
                    float neighborG = getEdgeWeight(current.dst, neighbor, state, extraParams); 
                    gScore.put(neighbor, (float) Integer.MAX_VALUE); 
                    openSet.add(new Node(neighbor, (float) Integer.MAX_VALUE, getHeuristicValue(neighbor, dst, state))); 
                    Path old = parents.get(current.dst); 
                    if (parents.getOrDefault(neighbor, null) != null) {  
                        parents.replace(neighbor, new Path(neighbor, neighborG + getHeuristicValue(neighbor, dst, state) - getHeuristicValue(current.dst, dst, state), old)); 
                    } else {parents.put(neighbor, new Path(neighbor, neighborG, old));} 
                    System.out.println("enemy is here!!!!!!!!!!!!!!!" + neighbor);}
            }
        } 


        return null;
    }

    public float getEdgeWeight(Vertex src,
                               Vertex dst,
                               StateView state,
                               ExtraParams extraParams) 
    {   // arount tree, 20f; around gold, -1f; other 5f. if overlap, add the two weights 
        
        float weight = this.getWeightNearTree().getOrDefault(dst, 5f);   
        return weight; 
    }

    public boolean shouldReplacePlan(StateView state,
                                     ExtraParams extraParams)
    {/////if (enemy next location)'s attack range covers our next step in algorithm, return true 
        int range = this.enemyChebyshevSightLimit; 
        Vertex nextVertex = this.getCurrentPlan().peek(); 
        int nextx = nextVertex.getXCoordinate(); 
        int nexty = nextVertex.getYCoordinate(); 

        Set<int[]> arounds = new HashSet<>(); 
        for (int j = -range - 1; j <= range + 1; j++) { 
            arounds.add(new int[] {nextx + range + 1, nexty + j}); 
            arounds.add(new int[] {nextx - range - 1, nexty + j}); 
        }      
        for (int j = -range - 1; j <= range + 1; j++) { 
            arounds.add(new int[] {nextx + j, nexty + range + 1}); 
            arounds.add(new int[] {nextx + j, nexty - range - 1}); 
        }         
        System.out.println(nextx + " " + nexty + " "); 
        for (int[] pair : arounds) {
            System.out.println("[" + pair[0] + ", " + pair[1] + "]");
        }
        for (int[] around : arounds) {
            int x = around[0];
            int  y = around[1]; 
            if (this.getOtherEnemyUnitIDs().contains(state.unitAt(x, y))) { 
                System.out.println("should replace plan"); 
                return true; 
            } 
        }      

        return false; 
    }

    //////////////////////////////// End of AStarAgent methods to override ///////////////////////////////

}

//////
/// 